package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.webdav.entity.WebdavDocument;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_TechClaimFile")
@Table(name = "WR_TECH_CLAIM_FILE", indexes = {
        @Index(name = "IDX_WR_TECH_CLAIM_FILE_TECH_CLAIM", columnList = "TECH_CLAIM_ID")
}, uniqueConstraints = {
        @UniqueConstraint(name = "UK_WR_TECH_CLAIM_FILE_WEBDAV_DOCUMENT", columnNames = "WEBDAV_DOCUMENT_ID")
})
public class TechClaimFile {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @OnDeleteInverse(DeletePolicy.CASCADE)
    @NotNull
    @JoinColumn(name = "TECH_CLAIM_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private TechClaim techClaim;

    @InstanceName
    @NotNull
    @Column(name = "NAME", nullable = false)
    private String name;

    @JoinColumn(name = "WEBDAV_DOCUMENT_ID")
    @OneToOne(fetch = FetchType.LAZY)
    private WebdavDocument webdavDocument;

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

    public TechClaim getTechClaim() {
        return techClaim;
    }

    public void setTechClaim(final TechClaim techClaim) {
        this.techClaim = techClaim;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public WebdavDocument getWebdavDocument() {
        return webdavDocument;
    }

    public void setWebdavDocument(final WebdavDocument webdavDocument) {
        this.webdavDocument = webdavDocument;
    }
}
