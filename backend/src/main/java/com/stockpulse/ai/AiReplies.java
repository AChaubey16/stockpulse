package com.stockpulse.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockpulse.domain.Source;
import com.stockpulse.strategy.PricingAdvice;
import com.stockpulse.strategy.ProductContext;
import com.stockpulse.strategy.ReorderAdvice;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Parses and bounds-checks the model's text. Anything suspicious throws, which triggers the rule fallback. */
final class AiReplies {

    // BigDecimal keeps the price exact
    private static final ObjectMapper JSON = new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static final BigDecimal MIN_FACTOR = new BigDecimal("0.3");
    private static final BigDecimal MAX_FACTOR = new BigDecimal("3");

    private AiReplies() {
    }

    // The model's "direction" is ignored: we derive it from the prices (see Direction.between).
    static PricingAdvice pricing(String text, ProductContext ctx) {
        JsonNode reply = parse(text);
        JsonNode value = reply.path("recommendedPrice");
        check(value.isNumber(), "recommendedPrice is not a number");
        BigDecimal price = value.decimalValue().setScale(2, RoundingMode.HALF_UP);
        check(price.signum() > 0
                        && price.compareTo(ctx.currentPrice().multiply(MIN_FACTOR)) >= 0
                        && price.compareTo(ctx.currentPrice().multiply(MAX_FACTOR)) <= 0,
                "recommendedPrice " + price + " is outside 0.3x-3x of " + ctx.currentPrice());
        return new PricingAdvice(price, confidence(reply), reasoning(reply), Source.AI);
    }

    static ReorderAdvice reorder(String text, ProductContext ctx) {
        JsonNode reply = parse(text);
        JsonNode quantity = reply.path("recommendedQuantity");
        check(quantity.isIntegralNumber() && quantity.canConvertToInt()
                        && quantity.intValue() > 0 && quantity.intValue() <= maxQuantity(ctx),
                "recommendedQuantity " + quantity + " is not a whole number from 1 to " + maxQuantity(ctx));
        return new ReorderAdvice(quantity.intValue(), ReorderAdvice.DEFAULT_LEAD_TIME_DAYS,
                confidence(reply), reasoning(reply), Source.AI);
    }

    static int maxQuantity(ProductContext ctx) {
        return 10 * ctx.reorderThreshold();
    }

    private static JsonNode parse(String text) {
        try {
            return JSON.readTree(text);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("reply is not valid JSON");
        }
    }

    private static double confidence(JsonNode reply) {
        JsonNode value = reply.path("confidence");
        check(value.isNumber() && value.doubleValue() >= 0 && value.doubleValue() <= 1, "confidence is not between 0 and 1");
        return value.doubleValue();
    }

    private static String reasoning(JsonNode reply) {
        String value = reply.path("reasoning").asText();
        check(!value.isBlank(), "reasoning is blank");
        return value;
    }

    private static void check(boolean ok, String problem) {
        if (!ok) {
            throw new IllegalArgumentException(problem);
        }
    }
}
