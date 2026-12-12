package Project.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

import Project.Model.DTO.Response.AiEvaluationResultDTO;
import Project.Model.Entity.AiEvaluation;
import Project.Repository.AiEvaluationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiEvaluationService {

    private final GeminiService geminiService;
    private final AiEvaluationRepository evaluationRepository;
    private final ObjectMapper objectMapper;

    @Value("${ai.eval.enabled:true}")
    private boolean evalEnabled;

    public AiEvaluation evaluateAndSave(
            String intentType,
            Integer productId,
            String userPrompt,
            String groundTruthContext,
            String aiResponse,
            long latencyMs) {

        if (!evalEnabled || aiResponse == null || aiResponse.isBlank()) {
            return null;
        }

        String judgePrompt = """
                Bạn là hệ thống QA đánh giá chất lượng câu trả lời của AI bán hàng (ProjectSkateBoard).
                Hãy chấm điểm câu trả lời của AI dựa trên câu hỏi khách hàng và dữ liệu gốc từ database.

                [LOẠI YÊU CẦU]: %s
                [CÂU HỎI KHÁCH HÀNG]:
                %s

                [DỮ LIỆU GỐC TỪ DATABASE (GROUND TRUTH)]:
                %s

                [CÂU TRẢ LỜI CỦA AI]:
                %s

                TIÊU CHÍ CHẤM ĐIỂM (Thang 1 - 5):
                1. accuracyScore (Độ chính xác): AI có báo đúng tên, giá tiền, tình trạng hàng trong dữ liệu gốc không? Nếu tự bịa sản phẩm hoặc sai giá -> 1-2 điểm.
                2. relevanceScore (Độ đúng trọng tâm): Có trả lời trực tiếp đúng ý khách hỏi không?
                3. helpfulnessScore (Tính hữu ích & Tự nhiên): Tư vấn có rõ ràng, thân thiện, dễ hiểu không?
                4. hallucinated (boolean): true nếu AI bịa ra thông tin/sản phẩm không có trong dữ liệu gốc.

                Trả về DUY NHẤT JSON hợp lệ (không markdown):
                {
                  "accuracyScore": 5,
                  "relevanceScore": 5,
                  "helpfulnessScore": 5,
                  "hallucinated": false,
                  "reasoning": "Nhận xét ngắn gọn 1-2 câu về điểm mạnh/yếu của câu trả lời."
                }
                """.formatted(
                intentType,
                userPrompt != null ? userPrompt : "",
                groundTruthContext != null ? groundTruthContext : "Không có dữ liệu sản phẩm cụ thể",
                aiResponse
        );

        try {
            String raw = geminiService.chat(judgePrompt);
            String clean = stripMarkdownJson(raw);
            AiEvaluationResultDTO result = objectMapper.readValue(clean, AiEvaluationResultDTO.class);

            int acc = clampScore(result.getAccuracyScore());
            int rel = clampScore(result.getRelevanceScore());
            int help = clampScore(result.getHelpfulnessScore());
            double overall = Math.round(((acc + rel + help) / 3.0) * 100.0) / 100.0;

            AiEvaluation entity = AiEvaluation.builder()
                    .intentType(intentType)
                    .productId(productId)
                    .userPrompt(userPrompt)
                    .groundTruthContext(groundTruthContext)
                    .aiResponse(aiResponse)
                    .accuracyScore(acc)
                    .relevanceScore(rel)
                    .helpfulnessScore(help)
                    .overallScore(overall)
                    .hallucinated(Boolean.TRUE.equals(result.getHallucinated()))
                    .judgeReasoning(result.getReasoning())
                    .latencyMs(latencyMs)
                    .build();

            AiEvaluation saved = evaluationRepository.save(entity);

            log.info("[AI-EVAL] intent={} | overall={}/5 (acc={}, rel={}, help={}) | hallucinated={} | latency={}ms | note={}",
                    intentType, overall, acc, rel, help, saved.getHallucinated(), latencyMs, saved.getJudgeReasoning());

            return saved;
        } catch (Exception e) {
            log.warn("Không thể chấm điểm câu trả lời AI: {}", e.getMessage());
            return null;
        }
    }

    private int clampScore(Integer score) {
        if (score == null) return 3;
        return Math.max(1, Math.min(5, score));
    }

    private String stripMarkdownJson(String raw) {
        if (raw == null) return "{}";
        String clean = raw.trim();
        if (clean.startsWith("```json")) clean = clean.substring(7);
        else if (clean.startsWith("```")) clean = clean.substring(3);
        if (clean.endsWith("```")) clean = clean.substring(0, clean.length() - 3);
        int start = clean.indexOf('{');
        int end = clean.lastIndexOf('}');
        if (start >= 0 && end > start) {
            clean = clean.substring(start, end + 1);
        }
        return clean.trim();
    }
}
