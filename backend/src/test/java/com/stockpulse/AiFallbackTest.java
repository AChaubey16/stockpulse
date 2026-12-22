package com.stockpulse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.stockpulse.ai.LLMGateway;
import com.stockpulse.domain.Category;
import com.stockpulse.domain.Source;
import com.stockpulse.domain.TriggerReason;
import com.stockpulse.strategy.CommerceAdvisor;
import com.stockpulse.strategy.ProductContext;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "stockpulse.strategy=ai")
class AiFallbackTest {

    private static final ProductContext LOW = new ProductContext("P", "Thing", Category.HOME, new BigDecimal("100.00"),
            5, 20, 3, 5, TriggerReason.INVENTORY_LOW);

    @MockitoBean
    LLMGateway llm;
    @Autowired
    CommerceAdvisor advisor;

    @ParameterizedTest
    @ValueSource(strings = {
            "Sure! I would raise it.",
            "",
            "{}",
            "{\"recommendedPrice\":0,\"confidence\":0.8,\"reasoning\":\"x\"}",
            "{\"recommendedPrice\":301,\"confidence\":0.8,\"reasoning\":\"x\"}",
            "{\"recommendedPrice\":29,\"confidence\":0.8,\"reasoning\":\"x\"}",
            "{\"recommendedPrice\":110,\"confidence\":1.2,\"reasoning\":\"x\"}",
            "{\"recommendedPrice\":110,\"confidence\":0.8,\"reasoning\":\" \"}"})
    void badPricingReplyFallsBackToRule(String reply) {
        when(llm.callLLM(anyString())).thenReturn(reply);
        assertThat(advisor.pricing(LOW).source()).isEqualTo(Source.RULE);
        assertThat(advisor.pricing(LOW).recommendedPrice()).isEqualTo("110.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "12.5", "201", "\"50\"", "99999999999"})
    void badReorderQuantityFallsBackToRule(String quantity) {
        when(llm.callLLM(anyString())).thenReturn("{\"recommendedQuantity\":%s,\"confidence\":0.8,\"reasoning\":\"x\"}".formatted(quantity));
        assertThat(advisor.reorder(LOW).source()).isEqualTo(Source.RULE);
        assertThat(advisor.reorder(LOW).recommendedQuantity()).isEqualTo(55);
    }

    @Test
    void oneFailedCallDoesNotLoseTheOther() {
        when(llm.callLLM(anyString())).thenThrow(new IllegalStateException("timeout"))
                .thenReturn("{\"recommendedQuantity\":80,\"confidence\":0.8,\"reasoning\":\"x\"}");
        assertThat(advisor.pricing(LOW).source()).isEqualTo(Source.RULE);
        assertThat(advisor.reorder(LOW).source()).isEqualTo(Source.AI);
    }
}
