package Project.Model.DTO.Response;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatFeedbackDashboardDTO {

    private long totalFeedback;
    private long helpfulCount;
    private long notHelpfulCount;
    private double helpfulRate;
    private Map<String, Long> reasonCounts;
    private List<ChatFeedbackResponseDTO> feedbacks;
}
