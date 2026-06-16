package com.smartcook.service;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

public class GeminiClient {
    private static final String API_KEY = ""; // Thay thế bằng API Key của bạn
    private static final String GEMINI_MODEL_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
            + API_KEY;
    private final HttpClient httpClient;

    public GeminiClient() {
        this.httpClient = HttpClient.newHttpClient();
    }

    /**
     * Smart Dropzone (Vision): Gửi Base64 ảnh nguyên liệu lên Gemini để trích xuất
     * mảng nguyên liệu
     */
    public List<String> extractIngredientsFromImage(String base64Image) throws Exception {
        String prompt = "Extract all ingredients visible in this image. Please list them clearly as JSON array of strings.";
        JSONObject payload = buildVisionPayload(prompt, base64Image);
        String responseBody = sendPostRequest(payload);

        String jsonResult = extractTextFromGeminiResponse(responseBody);
        return parseIngredientsFromJson(jsonResult);
    }

    /**
     * AI Flex-Recipe Logic: Gửi danh sách nguyên liệu và yêu cầu món ăn.
     * Yêu cầu trả về format JSON strict.
     */
    public JSONObject generateFlexRecipe(List<String> currentIngredients, String desiredRecipe) throws Exception {
        String prompt = String.format(
                "I have these ingredients: [%s]. I want to make: %s. " +
                        "Please respond STRICTLY in JSON format. " +
                        "If I have enough ingredients or miss slightly, provide a modified recipe. " +
                        "SUCCESS SCHEMA MUST BE: {\"name\": \"Recipe Name\", \"ingredients\": [\"Ingredient 1\", \"Ingredient 2\"], \"steps\": [\"Step 1\", \"Step 2\"]}. "
                        +
                        "If fatally missing core ingredients, return exactly this format: " +
                        "{\"error\": \"404_RECIPE\", \"suggestions\": [\"Alternative Dish 1\", \"Alternative Dish 2\", \"Alternative Dish 3\"]}.",
                String.join(", ", currentIngredients), desiredRecipe);

        JSONObject payload = buildTextPayload(prompt);
        String responseBody = sendPostRequest(payload);

        String jsonResult = extractTextFromGeminiResponse(responseBody);

        // Remove markdown formatting if Gemini returns ```json ... ```
        if (jsonResult.startsWith("```json")) {
            jsonResult = jsonResult.substring(7, jsonResult.length() - 3).trim();
        } else if (jsonResult.startsWith("```")) {
            jsonResult = jsonResult.substring(3, jsonResult.length() - 3).trim();
        }

        return new JSONObject(jsonResult);
    }

    private JSONObject buildVisionPayload(String promptText, String base64Image) {
        JSONObject textPart = new JSONObject().put("text", promptText);
        JSONObject inlineData = new JSONObject()
                .put("mimeType", "image/jpeg") // Giả định ảnh dạng JPEG
                .put("data", base64Image);
        JSONObject imagePart = new JSONObject().put("inlineData", inlineData);

        JSONObject parts = new JSONObject().put("parts", new JSONArray().put(textPart).put(imagePart));
        return new JSONObject().put("contents", new JSONArray().put(parts));
    }

    private JSONObject buildTextPayload(String promptText) {
        JSONObject textPart = new JSONObject().put("text", promptText);
        JSONObject parts = new JSONObject().put("parts", new JSONArray().put(textPart));
        return new JSONObject().put("contents", new JSONArray().put(parts));
    }

    private String sendPostRequest(JSONObject payload) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(GEMINI_MODEL_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return response.body();
    }

    private String extractTextFromGeminiResponse(String responseBody) {
        JSONObject responseJson = new JSONObject(responseBody);

        // Kiểm tra xem API có trả về lỗi (ví dụ: sai API Key, file quá lớn, v.v.)
        if (responseJson.has("error")) {
            JSONObject error = responseJson.getJSONObject("error");
            String errorMessage = error.optString("message", "Unknown API Error");
            throw new RuntimeException(errorMessage);
        }

        if (!responseJson.has("candidates")) {
            throw new RuntimeException("Unexpected Response: " + responseBody);
        }

        return responseJson.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text");
    }

    private List<String> parseIngredientsFromJson(String textResponse) {
        List<String> ingredients = new ArrayList<>();
        try {
            // Loại bỏ markdown nếu có
            if (textResponse.startsWith("```json")) {
                textResponse = textResponse.substring(7, textResponse.length() - 3).trim();
            } else if (textResponse.startsWith("```")) {
                textResponse = textResponse.substring(3, textResponse.length() - 3).trim();
            }

            JSONArray array = new JSONArray(textResponse);
            for (int i = 0; i < array.length(); i++) {
                ingredients.add(array.getString(i));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return ingredients;
    }
}
