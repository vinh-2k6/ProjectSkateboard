import React, { useState, useRef, useEffect } from 'react';
import { useLocation, Link } from 'react-router-dom';
import { sendChatMessage, submitChatFeedback } from '../services/chatService';
import OutfitRecommendationCard from './OutfitStylist/OutfitRecommendationCard';
import MarketComparisonCard from './MarketComparisonCard';

const FEEDBACK_REASONS = [
    'Thông tin không chính xác',
    'Không liên quan đến câu hỏi',
    'Câu trả lời khó hiểu',
    'Thiếu thông tin',
    'Khác',
];

const formatTime = (date = new Date()) =>
    date.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', hour12: false });

const ThumbsUpIcon = ({ className = 'w-4 h-4' }) => (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" className={className}>
        <path d="M7 10v12" />
        <path d="M15 5.88 14 10h5.83a2 2 0 0 1 1.92 2.56l-2.33 8A2 2 0 0 1 17.5 22H4a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2h2.76a2 2 0 0 0 1.79-1.11L12 2a3.13 3.13 0 0 1 3 3.88Z" />
    </svg>
);

const ThumbsDownIcon = ({ className = 'w-4 h-4' }) => (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" className={className}>
        <path d="M17 14V2" />
        <path d="M9 18.12 10 14H4.17a2 2 0 0 1-1.92-2.56l2.33-8A2 2 0 0 1 6.5 2H20a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-2.76a2 2 0 0 0-1.79 1.11L12 22a3.13 3.13 0 0 1-3-3.88Z" />
    </svg>
);

const MAX_IMAGE_DIM = 1024;

const compressImageToBase64 = (file) =>
    new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onerror = () => reject(new Error('Không đọc được file ảnh.'));
        reader.onload = () => {
            const img = new Image();
            img.onerror = () => reject(new Error('File không phải hình ảnh hợp lệ.'));
            img.onload = () => {
                let { width, height } = img;
                if (width > MAX_IMAGE_DIM || height > MAX_IMAGE_DIM) {
                    const ratio = Math.min(MAX_IMAGE_DIM / width, MAX_IMAGE_DIM / height);
                    width = Math.round(width * ratio);
                    height = Math.round(height * ratio);
                }
                const canvas = document.createElement('canvas');
                canvas.width = width;
                canvas.height = height;
                const ctx = canvas.getContext('2d');
                ctx.drawImage(img, 0, 0, width, height);
                const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
                const commaIdx = dataUrl.indexOf(',');
                resolve({
                    previewUrl: dataUrl,
                    base64: commaIdx >= 0 ? dataUrl.slice(commaIdx + 1) : dataUrl,
                    mimeType: 'image/jpeg',
                    name: file.name || 'outfit.jpg',
                });
            };
            img.src = reader.result;
        };
        reader.readAsDataURL(file);
    });

const Chatbot = () => {
    const [isOpen, setIsOpen] = useState(false);
    const [isExpanded, setIsExpanded] = useState(false);
    const [messages, setMessages] = useState([
        {
            sender: 'bot',
            text: 'Xin chào! Mình là tư vấn viên AI của Sneaker Store. Bạn có thể hỏi mẫu giày, gửi ảnh trang phục bạn mặc để mình chấm độ hợp & gợi ý phối đồ, hoặc so sánh sản phẩm với Shopee, Lazada, TikTok Shop.',
        },
    ]);
    const [input, setInput] = useState('');
    const [selectedImage, setSelectedImage] = useState(null);
    const [imageError, setImageError] = useState(null);
    const [loading, setLoading] = useState(false);
    const [pendingType, setPendingType] = useState(null);
    const chatEndRef = useRef(null);
    const fileInputRef = useRef(null);

    const location = useLocation();
    // Bắt productId nếu người dùng đang ở trang /products/:id
    const matchProduct = location.pathname.match(/^\/products\/(\d+)/);
    const currentProductId = matchProduct ? matchProduct[1] : null;

    // Tự động cuộn xuống tin nhắn mới nhất
    useEffect(() => {
        chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }, [messages, loading]);

    const handleFileSelected = async (file) => {
        if (!file) return;
        setImageError(null);
        if (!file.type?.startsWith('image/')) {
            setImageError('Vui lòng chọn file hình ảnh (JPG, PNG, WEBP).');
            return;
        }
        try {
            const prepared = await compressImageToBase64(file);
            setSelectedImage(prepared);
        } catch (err) {
            setImageError(err.message || 'Không thể xử lý ảnh này.');
        }
    };

    const handleFileInputChange = (e) => {
        const file = e.target.files?.[0];
        if (file) {
            handleFileSelected(file);
        }
        e.target.value = '';
    };

    const handlePaste = (e) => {
        const items = e.clipboardData?.items;
        if (!items) return;
        for (const item of items) {
            if (item.type?.startsWith('image/')) {
                const file = item.getAsFile();
                if (file) {
                    e.preventDefault();
                    handleFileSelected(file);
                    break;
                }
            }
        }
    };

    const handleSend = async (e, customText = null, options = {}) => {
        if (e && e.preventDefault) e.preventDefault();
        if (loading) return;

        const imageToSend = customText ? null : selectedImage;
        const rawText = (customText ?? input).trim();
        if (!rawText && !imageToSend) return;

        const userText =
            rawText ||
            (currentProductId
                ? 'Xem giúp mình bộ trang phục trong ảnh này kết hợp với đôi giày đang xem có hợp không, rồi gợi ý thêm phối đồ nhé!'
                : 'Xem giúp mình bộ trang phục trong ảnh này hợp với đôi giày nào và gợi ý thêm phối đồ nhé!');

        if (!customText) {
            setInput('');
            setSelectedImage(null);
            setImageError(null);
        }

        setMessages((prev) => [
            ...prev,
            {
                sender: 'user',
                text: userText,
                imagePreviewUrl: imageToSend?.previewUrl || null,
            },
        ]);

        const looksLikeCompare = /so sánh|so sanh|shopee|lazada|tiki|tiktok|supersports|mixsport|authentic shoes|jordan việt nam|myshoes|kingshoes|adidas việt nam|nike việt nam|bán lẻ/i.test(userText);
        setPendingType(
            imageToSend
                ? 'OUTFIT_IMAGE_ANALYSIS'
                : options.type || (looksLikeCompare ? 'MARKETPLACE_COMPARISON' : null)
        );
        setLoading(true);

        try {
            const requestOptions = { ...options };
            if (imageToSend) {
                requestOptions.imageBase64 = imageToSend.base64;
                requestOptions.imageMimeType = imageToSend.mimeType;
                requestOptions.type = 'OUTFIT_RECOMMENDATION';
            }
            const data = await sendChatMessage(userText, currentProductId, requestOptions);
            const hasCompatibilityCard =
                data.type === 'OUTFIT_RECOMMENDATION' && data.data?.compatibilityFeedback;
            const replyText = hasCompatibilityCard
                ? 'Mình đã phân tích trang phục trong ảnh của bạn! Xem đánh giá độ hợp với đôi giày và gợi ý phối đồ thêm bên dưới nhé:'
                : data.reply || data.message || 'Không có phản hồi từ hệ thống.';
            const aiResponseForEval = hasCompatibilityCard
                ? data.data.compatibilityFeedback
                : (data.reply || data.message || replyText);

            setMessages((prev) => [
                ...prev,
                {
                    sender: 'bot',
                    text: replyText,
                    aiResponseForEval,
                    userPrompt: userText,
                    productId: currentProductId ? Number(currentProductId) : null,
                    products: data.products,
                    type: data.type,
                    data: data.data,
                    timestamp: formatTime(),
                    canEvaluate: true,
                    feedback: {
                        id: null,
                        helpful: null,
                        reason: '',
                        comment: '',
                        requestFollowUp: true,
                        showNegativeForm: false,
                        submitted: false,
                        saving: false,
                        error: null,
                    },
                },
            ]);
        } catch {
            setMessages((prev) => [
                ...prev,
                {
                    sender: 'bot',
                    text: 'Rất tiếc, đã có lỗi xảy ra khi kết nối. Vui lòng thử lại sau!',
                    timestamp: formatTime(),
                    canEvaluate: false,
                },
            ]);
        } finally {
            setPendingType(null);
            setLoading(false);
        }
    };

    const updateMessageFeedback = (idx, updater) => {
        setMessages((prev) =>
            prev.map((m, i) => {
                if (i !== idx) return m;
                const current = m.feedback || {};
                const patch = typeof updater === 'function' ? updater(current) : updater;
                return { ...m, feedback: { ...current, ...patch } };
            })
        );
    };

    const handleVoteHelpful = async (idx, isHelpful) => {
        const msg = messages[idx];
        if (!msg || !msg.canEvaluate) return;
        const currentFb = msg.feedback || {};
        if (currentFb.saving) return;

        updateMessageFeedback(idx, {
            helpful: isHelpful,
            showNegativeForm: !isHelpful,
            submitted: isHelpful ? true : false,
            saving: true,
            error: null,
            ...(isHelpful ? { reason: '', comment: '' } : {}),
        });

        try {
            const saved = await submitChatFeedback({
                id: currentFb.id || null,
                productId: msg.productId || null,
                intentType: msg.type || 'TEXT',
                userPrompt: msg.userPrompt || '',
                aiResponse: msg.aiResponseForEval || msg.text,
                helpful: isHelpful,
                reason: isHelpful ? null : (currentFb.reason || null),
                comment: isHelpful ? null : (currentFb.comment || null),
            });
            updateMessageFeedback(idx, {
                id: saved?.id ?? currentFb.id ?? null,
                saving: false,
            });
        } catch (err) {
            const status = err?.response?.status;
            updateMessageFeedback(idx, {
                saving: false,
                error:
                    status === 401
                        ? 'Vui lòng đăng nhập để gửi đánh giá.'
                        : 'Không thể lưu đánh giá lúc này. Vui lòng thử lại.',
            });
        }
    };

    const handleSubmitNegativeFeedback = async (idx, forceFollowUp = null) => {
        const msg = messages[idx];
        if (!msg) return;
        const currentFb = msg.feedback || {};
        if (currentFb.saving) return;

        const wantFollowUp =
            forceFollowUp !== null ? forceFollowUp : currentFb.requestFollowUp !== false;

        updateMessageFeedback(idx, { saving: true, error: null });

        try {
            const saved = await submitChatFeedback({
                id: currentFb.id || null,
                productId: msg.productId || null,
                intentType: msg.type || 'TEXT',
                userPrompt: msg.userPrompt || '',
                aiResponse: msg.aiResponseForEval || msg.text,
                helpful: false,
                reason: currentFb.reason || null,
                comment: currentFb.comment?.trim() || null,
                requestFollowUp: wantFollowUp,
            });
            updateMessageFeedback(idx, {
                id: saved?.id ?? currentFb.id ?? null,
                saving: false,
                submitted: true,
                showNegativeForm: false,
            });

            if (wantFollowUp && saved?.followUpReply) {
                setMessages((prev) => [
                    ...prev,
                    {
                        sender: 'bot',
                        text: saved.followUpReply,
                        aiResponseForEval: saved.followUpReply,
                        userPrompt: `[Phản ánh: ${currentFb.reason || 'Chưa hữu ích'}] ${currentFb.comment?.trim() || msg.userPrompt || ''}`.trim(),
                        productId: msg.productId || null,
                        type: 'FOLLOW_UP_EXPLANATION',
                        isFollowUp: true,
                        timestamp: formatTime(),
                        canEvaluate: true,
                        feedback: {
                            id: null,
                            helpful: null,
                            reason: '',
                            comment: '',
                            requestFollowUp: true,
                            showNegativeForm: false,
                            submitted: false,
                            saving: false,
                            error: null,
                        },
                    },
                ]);
            }
        } catch (err) {
            const status = err?.response?.status;
            updateMessageFeedback(idx, {
                saving: false,
                error:
                    status === 401
                        ? 'Vui lòng đăng nhập để gửi đánh giá.'
                        : 'Không thể gửi chi tiết đánh giá. Vui lòng thử lại.',
            });
        }
    };

    const windowSizeClass = isExpanded
        ? 'w-[92vw] sm:w-[44rem] h-[82vh] max-h-[680px]'
        : 'w-80 sm:w-[30rem] h-[580px]';

    return (
        <div className="fixed bottom-6 right-6 z-50">
            {/* Cửa sổ Chat */}
            {isOpen && (
                <div className={`${windowSizeClass} bg-white rounded-2xl shadow-2xl border border-gray-200 flex flex-col mb-4 overflow-hidden animate-in fade-in slide-in-from-bottom-5 transition-all duration-200`}>
                    {/* Header */}
                    <div className="bg-black text-white p-4 flex justify-between items-center shadow-sm">
                        <div className="flex items-center gap-2">
                            <span className="w-2.5 h-2.5 bg-green-400 rounded-full animate-pulse"></span>
                            <div>
                                <h3 className="font-bold text-sm tracking-wide">Sneaker Store AI</h3>
                                <p className="text-[10px] text-gray-300">Tư vấn, chấm ảnh phối đồ &amp; so sánh sàn</p>
                            </div>
                        </div>
                        <div className="flex items-center gap-2">
                            <button
                                type="button"
                                onClick={() => setIsExpanded((v) => !v)}
                                title={isExpanded ? 'Thu gọn cửa sổ' : 'Mở rộng cửa sổ để xem bảng dễ hơn'}
                                className="text-gray-300 hover:text-white text-xs px-2 py-1 rounded border border-gray-700 hover:border-gray-500 focus:outline-none"
                            >
                                {isExpanded ? 'Thu gọn' : 'Mở rộng'}
                            </button>
                            <button
                                type="button"
                                onClick={() => setIsOpen(false)}
                                className="text-gray-400 hover:text-white text-xl font-bold focus:outline-none"
                            >
                                ✕
                            </button>
                        </div>
                    </div>

                    {/* Banner ngữ cảnh nếu đang xem 1 sản phẩm cụ thể */}
                    {currentProductId && (
                        <div className="bg-amber-50 border-b border-amber-200 px-3 py-2 text-xs text-amber-800 flex items-center justify-between gap-2">
                            <span>🎯 Đang xem sản phẩm #{currentProductId}</span>
                            <span className="text-[10px] bg-amber-200 px-1.5 py-0.5 rounded font-medium">
                                Thử ảnh đồ · Phối đồ · So sánh sàn
                            </span>
                        </div>
                    )}

                    {/* Nội dung tin nhắn */}
                    <div className="flex-1 p-4 overflow-y-auto space-y-3 bg-gray-50 text-sm">
                        {messages.map((msg, idx) => (
                            <div key={idx} className={`flex flex-col ${msg.sender === 'user' ? 'items-end' : 'items-start'}`}>
                                <div className={`max-w-[88%] p-3 rounded-2xl ${
                                    msg.sender === 'user'
                                        ? 'bg-black text-white rounded-br-none shadow-sm'
                                        : 'bg-white text-gray-800 border border-gray-200 rounded-bl-none shadow-sm'
                                }`}>
                                    {msg.sender === 'bot' && msg.timestamp && (
                                        <div className="flex items-center justify-between gap-2 mb-1">
                                            <span className="text-[10px] font-bold uppercase tracking-wider text-gray-400">
                                                AI Assistant
                                            </span>
                                            {msg.isFollowUp && (
                                                <span className="text-[10px] font-semibold bg-indigo-50 text-indigo-700 border border-indigo-200 px-1.5 py-0.5 rounded-full">
                                                    Giải thích lại theo góp ý
                                                </span>
                                            )}
                                        </div>
                                    )}
                                    {msg.imagePreviewUrl && (
                                        <img
                                            src={msg.imagePreviewUrl}
                                            alt="Ảnh trang phục người dùng gửi"
                                            className="mb-2 max-h-48 w-auto rounded-xl border border-white/20 object-cover"
                                        />
                                    )}
                                    <p className="whitespace-pre-line leading-relaxed">{msg.text}</p>
                                    {msg.sender === 'bot' && msg.timestamp && (
                                        <span className="block text-right text-[10px] text-gray-400 mt-1">
                                            {msg.timestamp}
                                        </span>
                                    )}
                                </div>

                                {/* Render Card Phối Đồ nếu loại message là OUTFIT_RECOMMENDATION */}
                                {msg.type === 'OUTFIT_RECOMMENDATION' && msg.data && (
                                    <div className="w-full mt-1">
                                        <OutfitRecommendationCard outfit={msg.data} />
                                    </div>
                                )}

                                {msg.type === 'MARKETPLACE_COMPARISON' && msg.data && (
                                    <MarketComparisonCard comparison={msg.data} />
                                )}

                                {/* Render danh sách sản phẩm gợi ý thông thường nếu có */}
                                {msg.type !== 'OUTFIT_RECOMMENDATION' && msg.type !== 'MARKETPLACE_COMPARISON' && msg.products && msg.products.length > 0 && (
                                    <div className="mt-2 w-full space-y-2">
                                        {msg.products.map((prod, pIdx) => (
                                            <Link
                                                to={`/products/${prod.id}`}
                                                key={pIdx}
                                                className="p-2.5 bg-white rounded-xl border border-gray-200 flex items-center gap-3 text-xs shadow-sm hover:border-black transition"
                                            >
                                                {prod.image && (
                                                    <img
                                                        src={prod.image}
                                                        alt={prod.name}
                                                        className="w-10 h-10 object-cover rounded-lg flex-shrink-0"
                                                        onError={(e) => { e.target.src = 'https://images.unsplash.com/photo-1542291026-7eec264c27ff'; }}
                                                    />
                                                )}
                                                <div className="flex-1 min-w-0">
                                                    <span className="font-semibold text-gray-900 truncate block">{prod.name}</span>
                                                    <span className="text-black font-bold">{prod.price?.toLocaleString()} đ</span>
                                                </div>
                                                <span className="text-gray-400 text-xs">Xem →</span>
                                            </Link>
                                        ))}
                                    </div>
                                )}

                                {/* Đánh giá câu trả lời của AI (👍 / 👎) */}
                                {msg.sender === 'bot' && msg.canEvaluate && (
                                    <div className="w-full mt-2 bg-white border border-gray-200 rounded-xl p-2.5 shadow-sm">
                                        <div className="flex items-center justify-between gap-2">
                                            <span className="text-xs font-semibold text-gray-700">
                                                Câu trả lời này có hữu ích không?
                                            </span>
                                            <div className="flex items-center gap-1.5 shrink-0">
                                                <button
                                                    type="button"
                                                    disabled={msg.feedback?.saving}
                                                    onClick={() => handleVoteHelpful(idx, true)}
                                                    title="Hữu ích"
                                                    aria-label="Hữu ích"
                                                    className={`w-8 h-8 rounded-full border flex items-center justify-center transition ${
                                                        msg.feedback?.helpful === true
                                                            ? 'bg-emerald-50 border-emerald-500 text-emerald-600 ring-2 ring-emerald-200'
                                                            : 'border-emerald-300 text-emerald-600 hover:bg-emerald-50'
                                                    } disabled:opacity-50`}
                                                >
                                                    <ThumbsUpIcon className="w-4 h-4" />
                                                </button>
                                                <button
                                                    type="button"
                                                    disabled={msg.feedback?.saving}
                                                    onClick={() => handleVoteHelpful(idx, false)}
                                                    title="Không hữu ích"
                                                    aria-label="Không hữu ích"
                                                    className={`w-8 h-8 rounded-full border flex items-center justify-center transition ${
                                                        msg.feedback?.helpful === false
                                                            ? 'bg-rose-50 border-rose-500 text-rose-600 ring-2 ring-rose-200'
                                                            : 'border-rose-300 text-rose-600 hover:bg-rose-50'
                                                    } disabled:opacity-50`}
                                                >
                                                    <ThumbsDownIcon className="w-4 h-4" />
                                                </button>
                                            </div>
                                        </div>

                                        {msg.feedback?.helpful === true && !msg.feedback?.error && (
                                            <p className="mt-1.5 text-[11px] text-emerald-700 font-medium">
                                                ✓ Cảm ơn bạn đã đánh giá hữu ích!
                                            </p>
                                        )}

                                        {msg.feedback?.helpful === false && msg.feedback?.submitted && !msg.feedback?.showNegativeForm && !msg.feedback?.error && (
                                            <div className="mt-1.5 flex items-center justify-between gap-2 text-[11px] text-gray-600">
                                                <span>✓ Đã ghi nhận góp ý của bạn. Cảm ơn bạn!</span>
                                                <button
                                                    type="button"
                                                    onClick={() => updateMessageFeedback(idx, { showNegativeForm: true })}
                                                    className="text-indigo-600 hover:underline font-medium shrink-0"
                                                >
                                                    Sửa góp ý
                                                </button>
                                            </div>
                                        )}

                                        {msg.feedback?.helpful === false && msg.feedback?.showNegativeForm && (
                                            <div className="mt-2.5 pt-2.5 border-t border-gray-100 space-y-2">
                                                <p className="text-[11px] text-gray-500 font-medium">
                                                    Lý do đánh giá (không bắt buộc)
                                                </p>
                                                <div className="border border-gray-200 rounded-xl p-2 space-y-1.5 bg-gray-50/70">
                                                    {FEEDBACK_REASONS.map((reason) => (
                                                        <label
                                                            key={reason}
                                                            className="flex items-center gap-2 text-xs text-gray-700 cursor-pointer py-0.5 hover:text-black"
                                                        >
                                                            <input
                                                                type="radio"
                                                                name={`chat-feedback-reason-${idx}`}
                                                                value={reason}
                                                                checked={msg.feedback?.reason === reason}
                                                                onChange={() =>
                                                                    updateMessageFeedback(idx, { reason })
                                                                }
                                                                className="accent-black"
                                                            />
                                                            <span>{reason}</span>
                                                        </label>
                                                    ))}
                                                </div>

                                                <textarea
                                                    rows={2}
                                                    value={msg.feedback?.comment || ''}
                                                    onChange={(e) =>
                                                        updateMessageFeedback(idx, { comment: e.target.value })
                                                    }
                                                    placeholder="Bạn có thể mô tả vấn đề cụ thể..."
                                                    className="w-full px-2.5 py-2 text-xs border border-gray-200 rounded-xl focus:outline-none focus:border-black resize-none bg-white"
                                                />

                                                <label className="flex items-center gap-2 text-[11px] text-gray-700 cursor-pointer select-none">
                                                    <input
                                                        type="checkbox"
                                                        checked={msg.feedback?.requestFollowUp !== false}
                                                        onChange={(e) =>
                                                            updateMessageFeedback(idx, { requestFollowUp: e.target.checked })
                                                        }
                                                        className="accent-black rounded"
                                                    />
                                                    <span>Nhờ AI giải thích / trả lời lại ngay theo góp ý này</span>
                                                </label>

                                                <div className="flex items-center justify-end gap-2">
                                                    <button
                                                        type="button"
                                                        disabled={msg.feedback?.saving}
                                                        onClick={() =>
                                                            updateMessageFeedback(idx, {
                                                                showNegativeForm: false,
                                                                submitted: true,
                                                            })
                                                        }
                                                        className="px-2.5 py-1 text-[11px] text-gray-600 border border-gray-200 rounded-lg hover:bg-gray-100"
                                                    >
                                                        Đóng
                                                    </button>
                                                    <button
                                                        type="button"
                                                        disabled={msg.feedback?.saving}
                                                        onClick={() => handleSubmitNegativeFeedback(idx)}
                                                        className="px-3 py-1 text-[11px] font-semibold bg-black text-white rounded-lg hover:bg-gray-800 disabled:opacity-50"
                                                    >
                                                        {msg.feedback?.saving
                                                            ? (msg.feedback?.requestFollowUp !== false ? 'AI đang giải thích lại...' : 'Đang gửi...')
                                                            : (msg.feedback?.requestFollowUp !== false ? 'Gửi & AI trả lời lại' : 'Gửi đánh giá')}
                                                    </button>
                                                </div>
                                            </div>
                                        )}

                                        {msg.feedback?.error && (
                                            <p className="mt-1.5 text-[11px] text-rose-600 font-medium">
                                                {msg.feedback.error}
                                            </p>
                                        )}
                                    </div>
                                )}
                            </div>
                        ))}
                        {loading && (
                            <div className="flex items-center gap-2 text-gray-500 text-xs italic bg-white p-2.5 rounded-xl border border-gray-100 max-w-[82%]">
                                <span className="inline-block w-2 h-2 bg-indigo-500 rounded-full animate-bounce"></span>
                                <span>
                                    {pendingType === 'OUTFIT_IMAGE_ANALYSIS'
                                        ? 'AI đang xem ảnh trang phục & chấm độ hợp với giày...'
                                        : pendingType === 'MARKETPLACE_COMPARISON'
                                            ? 'Đang đối chiếu các sàn & shop bán lẻ...'
                                            : pendingType === 'OUTFIT_RECOMMENDATION'
                                                ? 'AI Stylist đang lên set đồ...'
                                                : 'Đang soạn câu trả lời...'}
                                </span>
                            </div>
                        )}
                        <div ref={chatEndRef} />
                    </div>

                    {/* Gợi ý câu hỏi nhanh */}
                    {!loading && (
                        <div className="px-3 py-2 bg-gray-100 border-t border-gray-200 flex gap-1.5 overflow-x-auto text-[11px] no-scrollbar">
                            <button
                                type="button"
                                onClick={() => fileInputRef.current?.click()}
                                className="whitespace-nowrap px-2.5 py-1 bg-emerald-50 border border-emerald-200 text-emerald-700 font-medium rounded-full hover:bg-emerald-100"
                            >
                                📸 Gửi ảnh đồ đang mặc
                            </button>
                            {currentProductId ? (
                                <>
                                    <button
                                        type="button"
                                        onClick={() => handleSend(null, 'Gợi ý phối đồ phong cách Streetwear với đôi giày này?', { type: 'OUTFIT_RECOMMENDATION' })}
                                        className="whitespace-nowrap px-2.5 py-1 bg-indigo-50 border border-indigo-200 text-indigo-700 font-medium rounded-full hover:bg-indigo-100"
                                    >
                                        ✨ Phối đồ Streetwear
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => handleSend(null, 'Đôi này phối đồ đi học hoặc đi dạo phố thế nào?', { type: 'OUTFIT_RECOMMENDATION' })}
                                        className="whitespace-nowrap px-2.5 py-1 bg-white border border-gray-300 rounded-full hover:bg-gray-50 text-gray-700"
                                    >
                                        🎒 Set đồ đi học/dạo phố
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => handleSend(null, 'So sánh giá sản phẩm này với Shopee, Lazada, TikTok Shop', { type: 'MARKETPLACE_COMPARISON' })}
                                        className="whitespace-nowrap px-2.5 py-1 bg-amber-50 border border-amber-200 text-amber-800 font-medium rounded-full hover:bg-amber-100"
                                    >
                                        ⚖️ So sánh sàn
                                    </button>
                                </>
                            ) : (
                                <>
                                    <button
                                        type="button"
                                        onClick={() => handleSend(null, 'Gợi ý cho mình một set đồ phong cách Skater năng động', { type: 'OUTFIT_RECOMMENDATION' })}
                                        className="whitespace-nowrap px-2.5 py-1 bg-indigo-50 border border-indigo-200 text-indigo-700 font-medium rounded-full hover:bg-indigo-100"
                                    >
                                        ✨ Gợi ý Outfit Skater
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => handleSend(null, 'Tìm cho mình giày chạy bộ tốt nhất')}
                                        className="whitespace-nowrap px-2.5 py-1 bg-white border border-gray-300 rounded-full hover:bg-gray-50 text-gray-700"
                                    >
                                        👟 Giày chạy bộ
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => handleSend(null, 'So sánh giá với Shopee, Lazada, TikTok Shop', { type: 'MARKETPLACE_COMPARISON' })}
                                        className="whitespace-nowrap px-2.5 py-1 bg-amber-50 border border-amber-200 text-amber-800 font-medium rounded-full hover:bg-amber-100"
                                    >
                                        ⚖️ So sánh giá sàn
                                    </button>
                                </>
                            )}
                        </div>
                    )}

                    {/* Xem trước ảnh đã chọn */}
                    {(selectedImage || imageError) && (
                        <div className="px-3 pt-2 pb-1 bg-white border-t border-gray-100 flex items-center gap-2">
                            {selectedImage && (
                                <div className="relative inline-flex items-center gap-2 bg-gray-100 border border-gray-200 rounded-xl p-1.5 pr-7">
                                    <img
                                        src={selectedImage.previewUrl}
                                        alt="Ảnh xem trước"
                                        className="w-11 h-11 rounded-lg object-cover"
                                    />
                                    <div className="text-[11px] text-gray-700 max-w-[180px] truncate">
                                        <span className="font-semibold block truncate">{selectedImage.name}</span>
                                        <span className="text-[10px] text-emerald-600">Sẵn sàng kiểm tra phối đồ</span>
                                    </div>
                                    <button
                                        type="button"
                                        onClick={() => setSelectedImage(null)}
                                        className="absolute top-1 right-1 w-5 h-5 rounded-full bg-gray-800 text-white text-[10px] flex items-center justify-center hover:bg-black"
                                        title="Bỏ ảnh"
                                    >
                                        ✕
                                    </button>
                                </div>
                            )}
                            {imageError && (
                                <span className="text-[11px] text-rose-600 font-medium">{imageError}</span>
                            )}
                        </div>
                    )}

                    {/* Input nhập tin nhắn + nút tải ảnh */}
                    <form onSubmit={handleSend} className="p-3 bg-white border-t border-gray-200 flex items-center gap-2">
                        <input
                            ref={fileInputRef}
                            type="file"
                            accept="image/*"
                            onChange={handleFileInputChange}
                            className="hidden"
                        />
                        <button
                            type="button"
                            onClick={() => fileInputRef.current?.click()}
                            disabled={loading}
                            title="Gửi ảnh trang phục đang mặc để AI chấm độ hợp"
                            className="px-2.5 py-2 border border-gray-300 rounded-xl text-base hover:bg-gray-100 transition disabled:opacity-50"
                        >
                            📷
                        </button>
                        <input
                            type="text"
                            placeholder={
                                selectedImage
                                    ? 'Nhắn thêm yêu cầu (hoặc bấm Gửi luôn)...'
                                    : currentProductId
                                        ? 'Hỏi chi tiết, gửi ảnh đồ mặc hoặc so sánh sàn...'
                                        : 'Hỏi tìm giày, gửi ảnh đồ mặc, so sánh sàn...'
                            }
                            value={input}
                            onChange={(e) => setInput(e.target.value)}
                            onPaste={handlePaste}
                            className="flex-1 px-3 py-2 border rounded-xl text-sm focus:outline-none focus:border-black min-w-0"
                        />
                        <button
                            type="submit"
                            disabled={loading || (!input.trim() && !selectedImage)}
                            className="bg-black text-white px-4 py-2 rounded-xl text-sm font-semibold hover:bg-gray-800 transition disabled:opacity-50 shrink-0"
                        >
                            Gửi
                        </button>
                    </form>
                </div>
            )}

            {/* Nút Nổi Toggle Chat */}
            <button
                onClick={() => setIsOpen(!isOpen)}
                className="w-14 h-14 bg-black text-white rounded-full shadow-lg flex items-center justify-center text-2xl hover:scale-105 transition-transform duration-200 focus:outline-none"
            >
                💬
            </button>
        </div>
    );
};

export default Chatbot;
