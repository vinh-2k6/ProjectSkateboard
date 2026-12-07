package Project.Model.DTO.Response;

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
public class ComparisonRowDTO {

    private String criterion;

    private String ourValue;

    /** Keyed by platform code: SHOPEE, LAZADA, TIKTOK_SHOP */
    private Map<String, ComparisonCellDTO> platforms;
}
