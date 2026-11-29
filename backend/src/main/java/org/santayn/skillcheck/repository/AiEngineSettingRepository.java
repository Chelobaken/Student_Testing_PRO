package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.ai.AiEngineSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiEngineSettingRepository extends JpaRepository<AiEngineSetting, String> {
}
