import { defineStore } from 'pinia';
import request from '../utils/request.js';
import { clearToken, getStoredUser, getToken, setStoredUser, setToken } from '../utils/token.js';

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: getToken(),
    user: getStoredUser()
  }),
  actions: {
    async login(form) {
      const data = await request.post('/auth/login', form);
      this.token = data.token;
      this.user = data.user;
      setToken(data.token);
      setStoredUser(data.user);
      return data;
    },
    async loadMe() {
      const user = await request.get('/me');
      this.user = user;
      setStoredUser(user);
      return user;
    },
    logout() {
      this.token = '';
      this.user = null;
      clearToken();
    }
  }
});
