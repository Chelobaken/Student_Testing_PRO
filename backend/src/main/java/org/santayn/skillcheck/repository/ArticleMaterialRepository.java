package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.article.ArticleMaterial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ArticleMaterialRepository extends JpaRepository<ArticleMaterial, Integer> {

    List<ArticleMaterial> findByCourseArticleIdOrderByIdAsc(Integer courseArticleId);

    Optional<ArticleMaterial> findByIdAndCourseArticleId(Integer id, Integer courseArticleId);
}
