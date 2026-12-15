package Project.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import Project.Model.DTO.Response.ProductResponseDTO;

/**
 * Tiện ích chuẩn hóa câu hỏi tiếng Việt và tìm sản phẩm khớp nhất trong catalog
 * khi người dùng nhắc tên mẫu sản phẩm trong chat mà không truyền productId.
 */
final class ProductMessageMatcher {

    private static final Set<String> GENERIC_PRODUCT_TOKENS = Set.copyOf(List.of(
            "giay", "chay", "bo", "bong", "ro", "the", "thao",
            "sneaker", "running", "basketball", "lifestyle", "skater", "streetwear",
            "van", "truot", "skateboard",
            "nam", "nu", "unisex", "chinh", "hang",
            "da", "di", "choi", "hoc", "lam", "tap", "luyen",
            "doi", "mau", "chiec", "cai", "san", "pham"
    ));

    private static final Set<String> CHAT_STOP_TOKENS = Set.copyOf(List.of(
            "hay", "cho", "xem", "tim", "kiem", "tra", "check", "ho", "gium", "giup",
            "nho", "thu", "di", "nao", "nhi", "nhe", "a", "em", "anh", "chi", "ban",
            "ad", "shop", "oi", "minh", "toi", "tui", "cau", "nay", "kia", "do",
            "duoc", "khong", "ko", "k", "voi", "va", "tren", "duoi", "giua", "hoac",
            "gia", "o", "bao", "nhieu", "tien", "con", "het", "hang", "size", "co",
            "kich", "thuoc", "tiet", "thong", "tin", "mo", "ta", "gioi", "thieu",
            "danh", "dac", "diem", "chat", "lieu", "tot", "ben",
            "phoi", "mix", "outfit", "mac", "gi", "hop", "ket", "set", "phong", "cach",
            "so", "sanh", "chieu", "san", "khac", "cac", "nhung", "may", "thi", "truong",
            "shopee", "lazada", "tiki", "tiktok", "supersports", "mixsport", "authentic",
            "shoes", "myshoes", "kingshoes", "projectskateboard", "viet", "nam",
            "re", "hon", "dat", "chenh", "lech", "hien", "tai", "the", "ra", "sao",
            "muon", "can", "hoi", "tu", "van", "ve", "la", "cua", "nhu",
            "le", "marketplace", "vui", "long", "cam", "on",
            "xin", "chao", "hello", "hi", "alo", "hey", "tam", "biet", "bye", "thanks", "thank"
    ));

    private ProductMessageMatcher() {
    }

    /**
     * Loại bỏ các cụm từ nhiễu theo ranh giới từ (không cắt nhầm vào giữa từ như supernova/jordan).
     */
    static String stripNoisePhrases(String message, List<String> noisePhrases) {
        if (message == null || message.isBlank()) {
            return "";
        }
        String cleaned = message.toLowerCase(Locale.ROOT);
        List<String> sorted = new ArrayList<>(noisePhrases);
        sorted.sort(Comparator.comparingInt(String::length).reversed());

        for (String phrase : sorted) {
            if (phrase == null || phrase.isBlank()) {
                continue;
            }
            String regex = "(?<![\\p{L}\\p{N}])" + Pattern.quote(phrase.toLowerCase(Locale.ROOT)) + "(?![\\p{L}\\p{N}])";
            cleaned = cleaned.replaceAll(regex, " ");
        }
        return cleaned.replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    static String normalize(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String replaced = input.replace('đ', 'd').replace('Đ', 'D');
        String decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return decomposed.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    static List<String> tokenize(String normalized) {
        if (normalized == null || normalized.isBlank()) {
            return List.of();
        }
        return Arrays.stream(normalized.split("\\s+"))
                .filter(t -> !t.isBlank())
                .toList();
    }

    static boolean isOnlyGenericProductWords(String text) {
        List<String> tokens = tokenize(normalize(text));
        if (tokens.isEmpty()) {
            return true;
        }
        for (String token : tokens) {
            if (!GENERIC_PRODUCT_TOKENS.contains(token) && !CHAT_STOP_TOKENS.contains(token)) {
                return false;
            }
        }
        return true;
    }

    static ProductResponseDTO findMentionedProduct(ProductService productService, String userMessage) {
        if (productService == null || userMessage == null || userMessage.isBlank()) {
            return null;
        }
        if (isOnlyGenericProductWords(userMessage)) {
            return null;
        }
        List<ProductResponseDTO> catalog = fetchAllCatalog(productService);
        return findBestMatch(catalog, userMessage, true);
    }

    static ProductResponseDTO findBestMatch(List<ProductResponseDTO> catalog, String queryText, boolean requireDistinctive) {
        if (catalog == null || catalog.isEmpty() || queryText == null || queryText.isBlank()) {
            return null;
        }

        String normQuery = normalize(queryText);
        List<String> rawQueryTokens = tokenize(normQuery);
        if (rawQueryTokens.isEmpty()) {
            return null;
        }

        Set<String> queryTokenSet = new LinkedHashSet<>(rawQueryTokens);
        Set<String> meaningfulQueryTokens = new LinkedHashSet<>();
        for (String token : rawQueryTokens) {
            if (!CHAT_STOP_TOKENS.contains(token)) {
                meaningfulQueryTokens.add(token);
            }
        }
        if (meaningfulQueryTokens.isEmpty()) {
            return null;
        }

        Set<String> catalogBrands = new LinkedHashSet<>();
        for (ProductResponseDTO p : catalog) {
            if (p.getBrand() != null && p.getBrand().getName() != null) {
                String b = normalize(p.getBrand().getName());
                if (!b.isBlank()) {
                    catalogBrands.add(b);
                }
            }
        }

        Set<String> queryBrands = new LinkedHashSet<>();
        for (String brand : catalogBrands) {
            if (queryTokenSet.contains(brand) || normQuery.contains(brand)) {
                queryBrands.add(brand);
            }
        }

        Set<String> distinctiveQueryTokens = new LinkedHashSet<>();
        for (String token : meaningfulQueryTokens) {
            if (!GENERIC_PRODUCT_TOKENS.contains(token) && !catalogBrands.contains(token)) {
                distinctiveQueryTokens.add(token);
            }
        }

        ProductResponseDTO best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (ProductResponseDTO product : catalog) {
            if (product == null || product.getName() == null || product.getName().isBlank()) {
                continue;
            }

            String normName = normalize(product.getName());
            List<String> nameTokens = tokenize(normName);
            if (nameTokens.isEmpty()) {
                continue;
            }

            String normBrand = (product.getBrand() != null && product.getBrand().getName() != null)
                    ? normalize(product.getBrand().getName())
                    : "";

            // Nếu người dùng nhắc rõ một brand khác (vd "Nike") mà không nhắc brand của sản phẩm này -> bỏ qua
            if (!queryBrands.isEmpty() && !normBrand.isBlank() && !queryBrands.contains(normBrand)) {
                continue;
            }

            Set<String> nameTokenSet = new LinkedHashSet<>(nameTokens);
            Set<String> productDistinctiveTokens = new LinkedHashSet<>();
            for (String token : nameTokens) {
                if (!GENERIC_PRODUCT_TOKENS.contains(token) && !token.equals(normBrand)) {
                    productDistinctiveTokens.add(token);
                }
            }

            int matchedNameTokens = 0;
            for (String token : nameTokenSet) {
                if (meaningfulQueryTokens.contains(token) || queryTokenSet.contains(token)) {
                    matchedNameTokens++;
                }
            }

            int matchedDistinctive = 0;
            boolean hasUniqueAlphaOrSkuMatch = false;
            for (String token : productDistinctiveTokens) {
                if (queryTokenSet.contains(token)) {
                    matchedDistinctive++;
                    if (isUniqueModelToken(token)) {
                        hasUniqueAlphaOrSkuMatch = true;
                    }
                }
            }

            boolean brandMatched = !normBrand.isBlank() && queryBrands.contains(normBrand);
            boolean fullPhraseMatch = normName.length() >= 4 && normQuery.contains(normName);
            double distinctiveCoverage = productDistinctiveTokens.isEmpty()
                    ? 0.0
                    : (double) matchedDistinctive / productDistinctiveTokens.size();

            if (requireDistinctive) {
                boolean confident = fullPhraseMatch
                        || (matchedDistinctive >= 2 && distinctiveCoverage >= 0.5)
                        || (productDistinctiveTokens.size() == 1 && matchedDistinctive == 1 && (brandMatched || hasUniqueAlphaOrSkuMatch))
                        || (matchedDistinctive == 1 && hasUniqueAlphaOrSkuMatch);
                if (!confident) {
                    continue;
                }
            } else if (matchedNameTokens == 0) {
                continue;
            }

            int unmatchedDistinctiveQuery = 0;
            for (String qToken : distinctiveQueryTokens) {
                if (!nameTokenSet.contains(qToken)) {
                    unmatchedDistinctiveQuery++;
                }
            }

            int extraProductDistinctive = Math.max(0, productDistinctiveTokens.size() - matchedDistinctive);

            double score = (fullPhraseMatch ? 1000.0 : 0.0)
                    + (matchedDistinctive * 120.0)
                    + (distinctiveCoverage * 60.0)
                    + (matchedNameTokens * 15.0)
                    + (brandMatched ? 25.0 : 0.0)
                    - (unmatchedDistinctiveQuery * 30.0)
                    - (extraProductDistinctive * 8.0);

            if (score > bestScore) {
                bestScore = score;
                best = product;
            }
        }

        return best;
    }

    static List<ProductResponseDTO> findMatchingProducts(
            ProductService productService,
            String queryText,
            String brandFilter,
            String categoryFilter) {
        if (productService == null || queryText == null || queryText.isBlank()) {
            return List.of();
        }
        List<ProductResponseDTO> catalog = fetchAllCatalog(productService);
        if (catalog.isEmpty()) {
            return List.of();
        }

        String normBrandFilter = normalize(brandFilter);
        String normCategoryFilter = normalize(categoryFilter);

        List<ProductResponseDTO> filtered = catalog.stream()
                .filter(p -> normBrandFilter.isBlank()
                        || (p.getBrand() != null && normalize(p.getBrand().getName()).equals(normBrandFilter)))
                .filter(p -> normCategoryFilter.isBlank()
                        || (p.getCategory() != null && normalize(p.getCategory().getName()).equals(normCategoryFilter)))
                .toList();

        ProductResponseDTO best = findBestMatch(filtered, queryText, true);
        if (best != null) {
            return List.of(best);
        }

        List<ProductResponseDTO> scored = new ArrayList<>();
        Set<String> queryTokens = new LinkedHashSet<>(tokenize(normalize(queryText)));
        queryTokens.removeAll(CHAT_STOP_TOKENS);
        if (queryTokens.isEmpty()) {
            return List.of();
        }
        for (ProductResponseDTO p : filtered) {
            if (p.getName() == null) {
                continue;
            }
            Set<String> nameTokens = new LinkedHashSet<>(tokenize(normalize(p.getName())));
            long hits = queryTokens.stream().filter(nameTokens::contains).count();
            if (hits > 0 && hits >= Math.min(2, queryTokens.size())) {
                scored.add(p);
            }
        }
        return scored;
    }

    static String formatProductDetailsForPrompt(ProductResponseDTO product) {
        if (product == null) {
            return "";
        }
        String brandName = product.getBrand() != null ? product.getBrand().getName() : "ProjectSkateBoard";
        String categoryName = product.getCategory() != null ? product.getCategory().getName() : "Không xác định";
        String stockStatus = (product.getQuantity() != null && product.getQuantity() > 0)
                ? "Còn hàng (" + product.getQuantity() + " sản phẩm)"
                : "Tạm hết hàng";
        String formattedPrice = product.getPrice() != null
                ? String.format("%,d VNĐ", product.getPrice())
                : "Liên hệ";
        String sizesInfo = formatSizes(product);
        String description = (product.getDescription() != null && !product.getDescription().isBlank())
                ? product.getDescription()
                : "Chưa có mô tả chi tiết";

        return """
                - Tên sản phẩm: %s
                - Thương hiệu: %s
                - Danh mục: %s
                - Giá bán: %s
                - Tình trạng: %s
                - Kích cỡ / Tồn kho theo size: %s
                - Mô tả chi tiết: %s""".formatted(
                product.getName(),
                brandName,
                categoryName,
                formattedPrice,
                stockStatus,
                sizesInfo,
                description
        );
    }

    private static String formatSizes(ProductResponseDTO product) {
        if (product.getSizeDetails() != null && !product.getSizeDetails().isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (var sd : product.getSizeDetails()) {
                if (sd.getSize() == null) {
                    continue;
                }
                int qty = sd.getQuantity() != null ? sd.getQuantity() : 0;
                parts.add(qty > 0 ? ("Size " + sd.getSize() + " (còn " + qty + ")") : ("Size " + sd.getSize() + " (hết)"));
            }
            if (!parts.isEmpty()) {
                return String.join(", ", parts);
            }
        }
        if (product.getSizes() != null && !product.getSizes().isEmpty()) {
            return product.getSizes().stream()
                    .map(String::valueOf)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("Chưa cập nhật");
        }
        return "Chưa cập nhật";
    }

    private static boolean isUniqueModelToken(String token) {
        if (token == null || token.length() < 4) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isLetter(c)) {
                hasLetter = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            }
        }
        return (hasLetter && hasDigit) || token.length() >= 6;
    }

    private static List<ProductResponseDTO> fetchAllCatalog(ProductService productService) {
        try {
            List<ProductResponseDTO> all = productService.searchProducts(null, null, null, null, null);
            return all != null ? all : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }
}
