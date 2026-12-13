import api from './api';

export const sendChatMessage = async (message, productId = null, options = {}) => {
    const payload = {
        message: message || '',
        ...options,
    };
    if (productId) {
        payload.productId = Number(productId);
    }
    const response = await api.post('/chat', payload);
    return response.data;
};

export const submitChatFeedback = async (payload) => {
    const response = await api.post('/chat/feedback', payload);
    return response.data?.data || response.data;
};
