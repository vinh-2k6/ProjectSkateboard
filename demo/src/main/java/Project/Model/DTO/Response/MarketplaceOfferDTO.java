package Project.Model.DTO.Response;

import java.util.List;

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
public class MarketplaceOfferDTO {

    private String platform;

    private String platformLabel;

    /** Giá niêm yết chắc chắn: giá shop hoặc bản ghi đã lưu. */
    private Integer price;

    /** Khoảng giá AI khi chưa có bản ghi sàn. */
    private Integer priceMin;

    private Integer priceMax;

    private Double rating;

    private Integer soldCount;

    private String description;

    /** true nếu AI xác nhận sản phẩm trên sàn cùng mẫu/đặc điểm, false nếu không cùng, null nếu chưa đối chiếu */
    private Boolean matched;

    private String listingTitle;

    private String url;

    private String highlights;

    /** Những điểm thông số/đặc điểm khớp với sản phẩm của shop */
    private List<String> matchedPoints;

    /** Những điểm khác biệt hoặc thiếu so với sản phẩm của shop */
    private List<String> differences;

    /** Thông tin bổ sung khác về sản phẩm trên sàn (uy tín shop, mô tả thêm, lưu ý mua hàng) */
    private String extraInfo;

    /** STORE, CATALOG, ESTIMATE, SEARCH */
    private String source;

    private boolean ours;
}
