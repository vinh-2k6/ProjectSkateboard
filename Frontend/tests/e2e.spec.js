import { test, expect } from '@playwright/test';

test.describe('ProjectSkateBoard - Kiểm thử End-to-End (E2E)', () => {
  const FRONTEND_URL = 'http://localhost:5173';

  test('E2E-01: Truy cập trang chủ -> Chọn sản phẩm -> Mở Chatbot so sánh giá sàn', async ({ page }) => {
    // 1. Vào trang chủ
    await page.goto(FRONTEND_URL);
    await expect(page).toHaveTitle(/Skate|Shop|Project/i);

    // 2. Click vào sản phẩm đầu tiên hiển thị trên trang (không phụ thuộc ID cố định)
    const firstProductLink = page.locator('a[href^="/products/"]').first();
    await expect(firstProductLink).toBeVisible({ timeout: 10000 });
    await firstProductLink.click();

    // Đảm bảo đã chuyển sang trang chi tiết sản phẩm (/products/:id)
    await expect(page).toHaveURL(/\/products\/\d+/);

    // 3. Mở Chatbot ở góc dưới bên phải
    const chatButton = page.locator('div.fixed.bottom-6.right-6 button').first();
    await chatButton.click();

    // Kiểm tra Chatbot nhận diện ngữ cảnh sản phẩm đang xem
    await expect(page.getByText(/Đang xem sản phẩm #/)).toBeVisible();

    // 4. Gửi yêu cầu so sánh giá với Shopee, Lazada, TikTok Shop
    const chatInput = page.locator('div.fixed.bottom-6.right-6 input').first();
    await chatInput.fill('So sánh giá đôi này với Shopee, Lazada và TikTok Shop');
    await chatInput.press('Enter');

    // 5. Xác nhận thẻ so sánh đa sàn (MarketComparisonCard) hiển thị kết quả
    await expect(page.getByText('Shopee').first()).toBeVisible({ timeout: 20000 });
    await expect(page.getByText('Lazada').first()).toBeVisible();
    await expect(page.getByText('TikTok Shop').first()).toBeVisible();
  });

  test('E2E-02: Chatbot AI tư vấn phối đồ (Outfit Stylist)', async ({ page }) => {
    await page.goto(FRONTEND_URL);

    // Mở Chatbot ngay tại trang chủ
    const chatButton = page.locator('div.fixed.bottom-6.right-6 button').first();
    await chatButton.click();

    // Nhập câu hỏi phối đồ
    const chatInput = page.locator('div.fixed.bottom-6.right-6 input').first();
    await chatInput.fill('Gợi ý outfit streetwear đi trượt ván');
    await chatInput.press('Enter');

    // Kiểm tra thẻ gợi ý phối đồ hiển thị
    await expect(page.getByText('AI STYLIST')).toBeVisible({ timeout: 20000 });
    await expect(page.getByText('Mẹo từ Stylist:')).toBeVisible();
  });
});