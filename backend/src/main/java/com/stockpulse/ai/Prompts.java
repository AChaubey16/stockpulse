package com.stockpulse.ai;

import com.stockpulse.domain.TriggerReason;
import com.stockpulse.strategy.ProductContext;
import java.util.Locale;

/** Inventory-low and demand-spike are different merchandising decisions, so they get different prompts. */
final class Prompts {

    // Placeholders, not sample numbers: the model tends to copy samples into its answer
    private static final String PRICING_JSON = """

            Reply with JSON only, in exactly this shape:
            {"recommendedPrice": <number>, "direction": "INCREASE|DECREASE|HOLD", "confidence": <number from 0 to 1>, "reasoning": "2-3 plain sentences a merchandiser can act on"}
            """;

    private Prompts() {
    }

    static String pricing(ProductContext c) {
        boolean inventory = switch (c.reason()) {
            case INVENTORY_LOW -> true;
            case DEMAND_SPIKE -> false;
            case MANUAL, INITIAL -> c.lowStock(); // no signal of its own: use the prompt that fits the product
        };
        return (inventory ? inventoryLow(c) : demand(c)) + PRICING_JSON;
    }

    private static String inventoryLow(ProductContext c) {
        return """
                You are a merchandising analyst handling a product that is RUNNING OUT OF STOCK.
                %s
                %s
                Stock is %d against a reorder threshold of %d. A replenishment takes about 7 days.

                Choose between two opposite moves:
                - RAISE the price to protect the remaining units until the restock arrives. Fits when velocity is
                  healthy against the category, because the units will sell anyway. Risk: lost goodwill and slower sales.
                - DISCOUNT to clear the tail. Fits when velocity is weak, because the last units tie up cash and may
                  not be worth restocking. Risk: lost margin, and selling out sooner.
                HOLD is right if neither case is convincing.
                In the reasoning, name the option you rejected and what the merchandiser gives up with your choice.
                """.formatted(trigger(c), facts(c), c.stockLevel(), c.reorderThreshold());
    }

    private static String demand(ProductContext c) {
        return """
                You are a merchandising analyst judging DEMAND MOMENTUM for a product.
                %s
                %s
                It sold %d orders in the last 24h against a category peer average of %.1f. Current stock covers
                roughly %s at one unit per order.

                Decide whether to capture the demand with a MODEST increase (typically 3-10%%) or leave the price alone:
                - Raising it earns more on each sale while interest is high.
                - Raising it too far kills the momentum and pushes shoppers to alternatives.
                - Thin stock cover supports an increase; deep cover favours volume over margin.
                If velocity is not clearly above its peers there is no spike to capture, so prefer HOLD.
                In the reasoning, compare velocity with peers, mention stock cover, and say what could go wrong.
                """.formatted(trigger(c), facts(c), c.demandVelocity(), c.categoryAverage(), stockCover(c));
    }

    static String reorder(ProductContext c) {
        return """
                You are an inventory planner choosing a reorder quantity.
                %s
                %s
                Supplier lead time is 7 days. The simple baseline is 3x the threshold minus current stock = %d units.
                Improve on it: cover expected sales during the lead time plus a safety buffer, order more when velocity is
                above its peers, and less when it is weak, so cash is not tied up. Never exceed %d units.

                Reply with JSON only, in exactly this shape:
                {"recommendedQuantity": <whole number>, "confidence": <number from 0 to 1>, "reasoning": "2-3 plain sentences a merchandiser can act on"}
                """.formatted(trigger(c), facts(c), Math.max(1, c.reorderThreshold() * 3 - c.stockLevel()),
                AiReplies.maxQuantity(c));
    }

    private static String trigger(ProductContext c) {
        return "Why you are asked: " + switch (c.reason()) {
            case INVENTORY_LOW -> "stock just fell below the reorder threshold.";
            case DEMAND_SPIKE -> "demand velocity just spiked above its category.";
            case INITIAL -> "the product was just added with stock already below its threshold.";
            case MANUAL -> "a merchandiser requested a review.";
        };
    }

    private static String facts(ProductContext c) {
        return String.format(Locale.ROOT, """
                Product: %s
                Category: %s
                Current price: %s
                Stock level: %d
                Reorder threshold: %d
                Demand velocity (orders, last 24h): %d
                Category average velocity (other products): %.1f""",
                c.name(), c.category(), c.currentPrice(), c.stockLevel(), c.reorderThreshold(), c.demandVelocity(), c.categoryAverage());
    }

    private static String stockCover(ProductContext c) {
        return c.demandVelocity() == 0 ? "an unknown period (no orders yet)"
                : String.format(Locale.ROOT, "%.1f days", (double) c.stockLevel() / c.demandVelocity());
    }
}
