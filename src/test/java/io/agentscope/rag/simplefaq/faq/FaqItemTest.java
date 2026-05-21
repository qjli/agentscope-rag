package io.agentscope.rag.simplefaq.faq;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FaqItemTest {

    @Test
    void formatsKnowledgeText() {
        FaqItem item = new FaqItem();
        item.setId("faq-001");
        item.setCategory("账号");
        item.setQuestion("如何重置密码？");
        item.setAnswer("点击忘记密码。");

        String text = item.toKnowledgeText();
        assertThat(text).contains("[FAQ-faq-001]");
        assertThat(text).contains("如何重置密码？");
        assertThat(text).contains("点击忘记密码。");
    }
}
