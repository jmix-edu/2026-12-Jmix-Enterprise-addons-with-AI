package com.company.wagonrepair.view.knowledge;

import com.company.wagonrepair.ai.links.EntityLinks;
import com.company.wagonrepair.ai.rag.RagAnswerService;
import com.company.wagonrepair.ai.rag.RagChatProvider;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.router.Route;
import io.jmix.aichat.component.chat.AiChat;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;

/** Помощник по регламентам: чат по базе знаний (RAG), ответы со ссылками на статьи и записи. */
@Route(value = "knowledge-assistant", layout = MainView.class)
@ViewController(id = "wr_KnowledgeAssistantView")
@ViewDescriptor(path = "knowledge-assistant-view.xml")
public class KnowledgeAssistantView extends StandardView {

    @ViewComponent
    private AiChat<?> chat;

    @Autowired
    private RagAnswerService ragAnswerService;
    @Autowired
    private EntityLinks entityLinks;

    @Subscribe
    public void onInit(final InitEvent event) {
        chat.setLlmProvider(new RagChatProvider(ragAnswerService, entityLinks::visibleLinks, () -> null));
    }

    @Subscribe(id = "hintDeadlines", subject = "clickListener")
    public void onHintDeadlinesClick(final ClickEvent<Button> event) {
        chat.prompt(event.getSource().getText());
    }

    @Subscribe(id = "hintAmount", subject = "clickListener")
    public void onHintAmountClick(final ClickEvent<Button> event) {
        chat.prompt(event.getSource().getText());
    }

    @Subscribe(id = "hintWarranty", subject = "clickListener")
    public void onHintWarrantyClick(final ClickEvent<Button> event) {
        chat.prompt(event.getSource().getText());
    }
}
