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
public class ComparisonCellDTO {

    private String value;

    /** MATCH, MISMATCH, PARTIAL, UNKNOWN */
    private String status;
}
