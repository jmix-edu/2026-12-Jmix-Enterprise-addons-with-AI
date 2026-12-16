package com.company.wagonrepair.view.knowledge;

import com.company.wagonrepair.entity.KnowledgeArticle;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "knowledgeArticles", layout = MainView.class)
@ViewController(id = "wr_KnowledgeArticle.list")
@ViewDescriptor(path = "knowledge-article-list-view.xml")
@LookupComponent("knowledgeArticlesDataGrid")
@DialogMode(width = "64em")
public class KnowledgeArticleListView extends StandardListView<KnowledgeArticle> {
}
