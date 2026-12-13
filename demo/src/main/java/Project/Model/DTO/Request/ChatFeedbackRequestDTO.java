package Project.Model.DTO.Request;

import jakarta.validation.constraints.NotNull;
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
public class ChatFeedbackRequestDTO {

    private Integer id;

    private Integer productId;

    private String intentType;

    private String userPrompt;

    private String aiResponse;

    @NotNull(message = "Vui lòng chọn đánh giá hữu ích hoặc không hữu ích")
    private Boolean helpful;

    private String reason;

    private String comment;

    private Boolean requestFollowUp;
}
