package Project.Model.Enum;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public enum MarketplacePlatform {
    SHOPEE("Shopee", "https://shopee.vn/search?keyword=", true),
    LAZADA("Lazada", "https://www.lazada.vn/catalog/?q=", true),
    TIKTOK_SHOP("TikTok Shop", "https://shop.tiktok.com/search?q=", true),
    ADIDAS_VN("adidas Việt Nam", "https://www.adidas.com.vn/vi/search?q=", false),
    NIKE_VN("Nike Việt Nam", "https://www.nike.com/vn/w?q=", false),
    SUPERSPORTS("Supersports VN", "https://supersports.com.vn/search?q=", false),
    MIXSPORT("Mixsport", "https://mixsport.vn/search?q=", false),
    AUTHENTIC_SHOES("Authentic Shoes", "https://authentic-shoes.com/?s=", false),
    JORDAN_VN("Jordan Việt Nam", "https://jordanvietnam.vn/?s=", false),
    MYSHOES_VN("Myshoes.vn", "https://myshoes.vn/search?query=", false),
    KINGSHOES_VN("KingShoes", "https://kingshoes.vn/tim-kiem?q=", false);

    private final String label;
    private final String searchPrefix;
    private final boolean defaultVisible;

    MarketplacePlatform(String label, String searchPrefix, boolean defaultVisible) {
        this.label = label;
        this.searchPrefix = searchPrefix;
        this.defaultVisible = defaultVisible;
    }

    public String getLabel() {
        return label;
    }

    public boolean isDefaultVisible() {
        return defaultVisible;
    }

    public String searchUrl(String keyword) {
        String query = keyword == null ? "" : keyword.trim();
        return searchPrefix + URLEncoder.encode(query, StandardCharsets.UTF_8);
    }
}
