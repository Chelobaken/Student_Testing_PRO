package org.santayn.skillcheck.models.article;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "`ArticleMaterials`")
public class ArticleMaterial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`Id`")
    private Integer id;

    @Column(name = "`CourseArticleId`", nullable = false)
    private Integer courseArticleId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`CourseArticleId`", referencedColumnName = "`Id`", insertable = false, updatable = false)
    private Article article;

    @Column(name = "`FileName`", nullable = false, length = 255)
    private String fileName;

    @Column(name = "`StoredPath`", nullable = false, length = 512)
    private String storedPath;

    @Column(name = "`ContentType`", length = 255)
    private String contentType;

    @Column(name = "`SizeBytes`", nullable = false)
    private long sizeBytes;

    @Column(name = "`UploadedAtUtc`", nullable = false)
    private Instant uploadedAtUtc;
}
