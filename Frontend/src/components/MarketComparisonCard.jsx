import { Link } from 'react-router-dom';

const PLATFORM_STYLE = {
    PROJECT_SKATEBOARD: 'bg-black text-white',
    SHOPEE: 'bg-orange-500 text-white',
    LAZADA: 'bg-blue-600 text-white',
    TIKI: 'bg-sky-500 text-white',
    TIKTOK_SHOP: 'bg-gray-900 text-white',
    ADIDAS_VN: 'bg-neutral-900 text-white',
    NIKE_VN: 'bg-zinc-800 text-white',
    SUPERSPORTS: 'bg-emerald-600 text-white',
    MIXSPORT: 'bg-teal-600 text-white',
    AUTHENTIC_SHOES: 'bg-purple-600 text-white',
    JORDAN_VN: 'bg-red-600 text-white',
    MYSHOES_VN: 'bg-indigo-600 text-white',
    KINGSHOES_VN: 'bg-amber-600 text-white',
};

const DEFAULT_EXTERNAL_PLATFORMS = [
    { key: 'SHOPEE', label: 'Shopee' },
    { key: 'LAZADA', label: 'Lazada' },
    { key: 'TIKTOK_SHOP', label: 'TikTok Shop' },
];

const STATUS_BADGE = {
    MATCH: {
        label: '✓ Khớp',
        className: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    },
    PARTIAL: {
        label: '~ Gần khớp',
        className: 'bg-amber-50 text-amber-700 border-amber-200',
    },
    MISMATCH: {
        label: '✕ Khác',
        className: 'bg-rose-50 text-rose-700 border-rose-200',
    },
    UNKNOWN: {
        label: '—',
        className: 'bg-gray-100 text-gray-500 border-gray-200',
    },
};

const formatVnd = (value) => {
    if (value == null || Number.isNaN(Number(value))) return null;
    return `${Number(value).toLocaleString('vi-VN')} đ`;
};

const priceLabel = (offer) => {
    if (offer.price != null) return formatVnd(offer.price);
    if (offer.priceMin != null && offer.priceMax != null) {
        return `${formatVnd(offer.priceMin)} – ${formatVnd(offer.priceMax)}`;
    }
    return 'Mở sàn để xem giá';
};

const sourceLabel = (offer) => {
    if (offer.source === 'STORE') return 'Giá shop';
    if (offer.source === 'CATALOG') return 'Đã lưu';
    if (offer.source === 'ESTIMATE') return 'Ước lượng AI';
    return 'Tìm kiếm sàn';
};

const priceDiffText = (offerPrice, ourPrice) => {
    if (offerPrice == null || ourPrice == null) return null;
    const diff = offerPrice - ourPrice;
    if (diff === 0) return 'Bằng giá shop';
    if (diff < 0) return `Thấp hơn ${formatVnd(Math.abs(diff))}`;
    return `Cao hơn ${formatVnd(diff)}`;
};

const MarketComparisonCard = ({ comparison }) => {
    if (!comparison?.offers?.length) return null;

    const ourOffer = comparison.offers.find((offer) => offer.ours);
    const externalOffers = comparison.offers.filter((offer) => !offer.ours);
    const ourPrice = ourOffer?.price ?? comparison.product?.price ?? null;

    const exactPrices = comparison.offers
        .map((offer) => offer.price)
        .filter((price) => price != null);
    const lowest = exactPrices.length > 1 ? Math.min(...exactPrices) : null;

    const rows = comparison.comparisonRows || [];
    const externalColumns = externalOffers.length > 0
        ? externalOffers.map((offer) => ({
            key: offer.platform,
            label: offer.platformLabel || offer.platform,
        }))
        : DEFAULT_EXTERNAL_PLATFORMS;

    return (
        <div className="w-full mt-1 rounded-2xl border border-gray-200 bg-white shadow-sm overflow-hidden text-xs">
            {/* Header */}
            <div className="px-3.5 py-2.5 bg-gray-950 text-white flex items-start justify-between gap-2">
                <div className="min-w-0">
                    <p className="text-[10px] uppercase tracking-wide text-amber-300 font-semibold">
                        Đối chiếu &amp; So sánh đa sàn
                    </p>
                    <p className="font-semibold text-sm leading-snug truncate">
                        {comparison.product?.name || 'Sản phẩm Sneaker Store'}
                    </p>
                </div>
                {comparison.verdict && (
                    <span className="shrink-0 max-w-[48%] text-[10px] leading-snug bg-amber-400 text-black font-semibold px-2 py-1 rounded-lg">
                        {comparison.verdict}
                    </span>
                )}
            </div>

            {/* Thanh thông tin shop của bạn */}
            {ourOffer && (
                <div className="px-3.5 py-2 bg-amber-50/80 border-b border-amber-100 flex items-center justify-between gap-2 flex-wrap">
                    <div className="flex items-center gap-2 min-w-0">
                        <span className={`px-1.5 py-0.5 rounded text-[10px] font-bold ${PLATFORM_STYLE.PROJECT_SKATEBOARD}`}>
                            {!ourOffer.platformLabel || ourOffer.platformLabel === 'ProjectSkateBoard' ? 'Sneaker Store' : ourOffer.platformLabel}
                        </span>
                        <span className="text-[11px] font-bold text-gray-900">
                            {priceLabel(ourOffer)}
                        </span>
                        {ourOffer.highlights && (
                            <span className="text-[10px] text-gray-600 truncate">
                                · {ourOffer.highlights}
                            </span>
                        )}
                    </div>
                    {ourOffer.url && (
                        <Link
                            to={ourOffer.url}
                            className="text-[10px] font-semibold text-amber-900 underline hover:text-black shrink-0"
                        >
                            Xem tại shop →
                        </Link>
                    )}
                </div>
            )}

            {/* BẢNG ĐỐI CHIẾU ĐIỂM KHỚP */}
            {rows.length > 0 && (
                <div className="border-b border-gray-200">
                    <div className="px-3.5 py-2 bg-gray-50 border-b border-gray-200 flex items-center justify-between">
                        <span className="text-[11px] font-bold text-gray-800">
                            📊 Bảng đối chiếu điểm khớp thông tin sản phẩm
                        </span>
                        <span className="text-[10px] text-gray-500">
                            Kéo ngang để xem đầy đủ
                        </span>
                    </div>
                    <div className="overflow-x-auto">
                        <table className="w-full min-w-[540px] border-collapse text-left text-[11px]">
                            <thead>
                                <tr className="bg-gray-100 text-gray-700 border-b border-gray-200">
                                    <th className="py-2 px-2.5 font-semibold w-[110px]">Tiêu chí</th>
                                    <th className="py-2 px-2.5 font-semibold bg-amber-50/70 text-gray-900 min-w-[115px]">
                                        Sàn của bạn
                                    </th>
                                    {externalColumns.map((plat) => (
                                        <th key={plat.key} className="py-2 px-2.5 font-semibold min-w-[115px]">
                                            {plat.label}
                                        </th>
                                    ))}
                                </tr>
                            </thead>
                            <tbody className="divide-y divide-gray-100">
                                {rows.map((row, idx) => (
                                    <tr key={idx} className="align-top hover:bg-gray-50/60">
                                        <td className="py-2 px-2.5 font-semibold text-gray-800 bg-gray-50/40">
                                            {row.criterion}
                                        </td>
                                        <td className="py-2 px-2.5 text-gray-900 font-medium bg-amber-50/30">
                                            {row.ourValue}
                                        </td>
                                        {externalColumns.map((plat) => {
                                            const cell = row.platforms?.[plat.key] || { value: '—', status: 'UNKNOWN' };
                                            const badge = STATUS_BADGE[cell.status] || STATUS_BADGE.UNKNOWN;
                                            return (
                                                <td key={plat.key} className="py-2 px-2.5">
                                                    <span className={`inline-block text-[9px] font-semibold px-1.5 py-0.5 rounded border mb-1 ${badge.className}`}>
                                                        {badge.label}
                                                    </span>
                                                    <p className="text-[11px] text-gray-700 leading-snug">
                                                        {cell.value}
                                                    </p>
                                                </td>
                                            );
                                        })}
                                    </tr>
                                ))}
                            </tbody>
                        </table>
                    </div>
                </div>
            )}

            {/* DƯỚI BẢNG: THÔNG TIN KHÁC VỀ SẢN PHẨM CỦA CÁC SÀN KHÁC */}
            <div className="px-3.5 py-2 bg-gray-50 border-b border-gray-100">
                <span className="text-[11px] font-bold text-gray-800">
                    🔎 Thông tin khác về sản phẩm trên các sàn
                </span>
            </div>

            <div className="divide-y divide-gray-100">
                {externalOffers.map((offer) => {
                    const isLowest = lowest != null && offer.price != null && offer.price === lowest;
                    const diffLabel = priceDiffText(offer.price, ourPrice);
                    const external = offer.url && !offer.url.startsWith('/');

                    return (
                        <div key={offer.platform} className="px-3.5 py-3 hover:bg-gray-50/70 space-y-1.5">
                            <div className="flex items-center justify-between gap-2 flex-wrap">
                                <div className="flex items-center gap-1.5 min-w-0 flex-wrap">
                                    <span className={`shrink-0 px-1.5 py-0.5 rounded text-[10px] font-bold ${PLATFORM_STYLE[offer.platform] || 'bg-gray-200 text-gray-800'}`}>
                                        {offer.platformLabel || offer.platform}
                                    </span>
                                    <span className="text-[10px] text-gray-500">{sourceLabel(offer)}</span>
                                    {offer.matched === true && (
                                        <span className="text-[9px] font-semibold text-emerald-700 bg-emerald-50 border border-emerald-200 px-1.5 py-0.5 rounded-full">
                                            Khớp đặc điểm
                                        </span>
                                    )}
                                    {offer.matched === false && (
                                        <span className="text-[9px] font-semibold text-rose-700 bg-rose-50 border border-rose-200 px-1.5 py-0.5 rounded-full">
                                            Khác phiên bản
                                        </span>
                                    )}
                                </div>

                                {offer.url && (
                                    external ? (
                                        <a
                                            href={offer.url}
                                            target="_blank"
                                            rel="noreferrer"
                                            className="text-[10px] font-semibold text-blue-600 hover:underline shrink-0"
                                        >
                                            Mở trên {offer.platformLabel || offer.platform} ↗
                                        </a>
                                    ) : (
                                        <Link to={offer.url} className="text-[10px] font-semibold text-blue-600 hover:underline shrink-0">
                                            Xem →
                                        </Link>
                                    )
                                )}
                            </div>

                            {/* Tên bài đăng trên sàn */}
                            {offer.listingTitle && (
                                <p className="font-semibold text-gray-900 text-[11px] leading-snug">
                                    {offer.listingTitle}
                                </p>
                            )}

                            {/* Giá, chênh lệch và đánh giá/lượt bán */}
                            <div className="flex items-center justify-between gap-2 flex-wrap">
                                <div className="flex items-center gap-2 flex-wrap">
                                    <span className="font-bold text-gray-900 text-xs">
                                        {priceLabel(offer)}
                                    </span>
                                    {diffLabel && (
                                        <span className="text-[10px] text-gray-500">
                                            ({diffLabel})
                                        </span>
                                    )}
                                    {isLowest && (
                                        <span className="text-[10px] font-semibold text-emerald-700 bg-emerald-50 border border-emerald-200 px-1.5 py-0.5 rounded-full">
                                            Thấp nhất
                                        </span>
                                    )}
                                </div>
                                {(offer.rating || offer.soldCount) && (
                                    <span className="text-[10px] text-gray-600 font-medium">
                                        {[
                                            offer.rating ? `⭐ ${offer.rating}` : null,
                                            offer.soldCount ? `${offer.soldCount.toLocaleString('vi-VN')} đã bán` : null,
                                        ].filter(Boolean).join(' · ')}
                                    </span>
                                )}
                            </div>

                            {/* Điểm khớp & Điểm khác */}
                            {((offer.matchedPoints && offer.matchedPoints.length > 0) || (offer.differences && offer.differences.length > 0)) && (
                                <div className="flex flex-wrap gap-1 pt-0.5">
                                    {offer.matchedPoints?.map((pt, i) => (
                                        <span key={`m-${i}`} className="text-[10px] bg-emerald-50 text-emerald-700 border border-emerald-200 px-1.5 py-0.5 rounded">
                                            ✓ {pt}
                                        </span>
                                    ))}
                                    {offer.differences?.map((diff, i) => (
                                        <span key={`d-${i}`} className="text-[10px] bg-rose-50 text-rose-700 border border-rose-200 px-1.5 py-0.5 rounded">
                                            ✕ {diff}
                                        </span>
                                    ))}
                                </div>
                            )}

                            {/* Thông tin bổ sung khác */}
                            {offer.extraInfo && (
                                <p className="text-[11px] text-gray-700 leading-relaxed bg-gray-50 border border-gray-100 rounded-lg px-2.5 py-1.5">
                                    {offer.extraInfo}
                                </p>
                            )}
                            {offer.highlights && offer.highlights !== offer.extraInfo && (
                                <p className="text-[11px] text-gray-600 leading-relaxed">
                                    {offer.highlights}
                                </p>
                            )}
                        </div>
                    );
                })}
            </div>

            {comparison.disclaimer && (
                <p className="px-3.5 py-2 text-[10px] leading-relaxed text-gray-500 bg-gray-50 border-t border-gray-100">
                    {comparison.disclaimer}
                </p>
            )}
        </div>
    );
};

export default MarketComparisonCard;
