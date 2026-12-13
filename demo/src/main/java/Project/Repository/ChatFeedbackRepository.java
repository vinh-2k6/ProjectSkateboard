package Project.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import Project.Model.Entity.ChatFeedback;

@Repository
public interface ChatFeedbackRepository extends JpaRepository<ChatFeedback, Integer> {
    List<ChatFeedback> findAllByOrderByCreatedAtDesc();
}
