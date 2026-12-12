package Project.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import Project.Model.Entity.AiEvaluation;

@Repository
public interface AiEvaluationRepository extends JpaRepository<AiEvaluation, Integer> {
    List<AiEvaluation> findTop20ByOrderByCreatedAtDesc();
}
