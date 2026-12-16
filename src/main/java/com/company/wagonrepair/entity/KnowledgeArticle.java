package com.company.wagonrepair.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Статья базы знаний: регламенты и инструкции, по которым отвечает ИИ-помощник (RAG).
 * Текст - Markdown, заголовки разделов «## ...» помогают поиску по фрагментам.
 */
@JmixEntity
@Entity(name = "wr_KnowledgeArticle")
@Table(name = "WR_KNOWLEDGE_ARTICLE")
public class KnowledgeArticle {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @InstanceName
    @NotNull
    @Column(name = "TITLE", nullable = false)
    private String title;

    @Column(name = "CATEGORY", length = 100)
    private String category;

    @NotNull
    @Lob
    @Column(name = "CONTENT", nullable = false)
    private String content;

    public UUID getId() {
        return id;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(final Integer version) {
        this.version = version;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(final String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(final String category) {
        this.category = category;
    }

    public String getContent() {
        return content;
    }

    public void setContent(final String content) {
        this.content = content;
    }
}
