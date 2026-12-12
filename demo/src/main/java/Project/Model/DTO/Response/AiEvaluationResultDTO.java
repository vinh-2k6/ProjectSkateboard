package Project.Model.DTO.Response;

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
public class AiEvaluationResultDTO {
    private Integer accuracyScore;
    private Integer relevanceScore;
    private Integer helpfulnessScore;
    private Boolean hallucinated;
    private String reasoning;
}
