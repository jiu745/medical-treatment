import axios from 'axios';
import { ElMessage } from 'element-plus';
import router from '../router/index.js';
import { clearToken, getToken } from './token.js';

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000
});

service.interceptors.request.use((config) => {
  const token = getToken();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

service.interceptors.response.use(
  (response) => {
    const payload = response.data;
    if (!payload || payload.code === undefined) return payload;
    if (payload.code !== 0) {
      ElMessage.error(payload.message || '请求失败');
      return Promise.reject(new Error(payload.message || '请求失败'));
    }
    return payload.data;
  },
  (error) => {
    const status = error?.response?.status;
    const message = error?.response?.data?.message || error.message || '网络异常';
    if (status === 401) {
      clearToken();
      router.replace('/login');
    }
    if (!error?.config?.silentError) ElMessage.error(message);
    return Promise.reject(error);
  }
);

export default service;
