package com.company.wagonrepair.view.knowledge;

import com.company.wagonrepair.entity.KnowledgeArticle;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

/** Статья базы знаний: текст правится в markdownEditor с предпросмотром. */
@Route(value = "knowledgeArticles/:id", layout = MainView.class)
@ViewController(id = "wr_KnowledgeArticle.detail")
@ViewDescriptor(path = "knowledge-article-detail-view.xml")
@EditedEntityContainer("knowledgeArticleDc")
public class KnowledgeArticleDetailView extends StandardDetailView<KnowledgeArticle> {
}
