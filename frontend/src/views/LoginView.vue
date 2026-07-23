<template>
  <div class="login-page">
    <section class="login-panel">
      <div class="login-brand">
        <div class="login-brand-mark" aria-hidden="true">
          <el-icon><FirstAidKit /></el-icon>
        </div>
        <div>
          <strong>医保中心</strong>
          <span>医保中心报销系统</span>
        </div>
      </div>

      <h1>欢迎登录</h1>
      <p>使用医保经办员账号进入本地演示系统。</p>

      <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="账号：admin">
            <template #prefix><el-icon><User /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="密码：admin123">
            <template #prefix><el-icon><Lock /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-button class="login-button" type="primary" :loading="loading" @click="submit">登录系统</el-button>
      </el-form>
    </section>

  </div>
</template>

<script setup>
import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { useAuthStore } from '../stores/auth.js';

const router = useRouter();
const route = useRoute();
const auth = useAuthStore();
const formRef = ref();
const loading = ref(false);
const form = reactive({
  username: 'admin',
  password: 'admin123'
});

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
};

async function submit() {
  await formRef.value?.validate();
  loading.value = true;
  try {
    await auth.login(form);
    ElMessage.success('登录成功');
    router.replace(route.query.redirect || '/dashboard');
  } finally {
    loading.value = false;
  }
}
</script>

<style scoped>
.login-page {
  display: grid;
  min-height: 100vh;
  grid-template-columns: minmax(340px, 460px) minmax(0, 1fr);
  background:
    linear-gradient(90deg, rgba(84, 184, 242, 0.88), rgba(255, 255, 255, 0.72)),
    radial-gradient(circle at 78% 24%, rgba(255, 255, 255, 0.62) 0%, rgba(255, 255, 255, 0.62) 18%, transparent 34%),
    linear-gradient(145deg, #eaf8ff 0%, #f7fbff 46%, #f3f5ff 100%);
}

.login-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 52px;
  background: rgba(255, 255, 255, 0.94);
}

.login-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 70px;
}

.login-brand-mark {
  display: grid;
  width: 50px;
  height: 50px;
  place-items: center;
  border-radius: 18px;
  background: var(--brand-soft, #ecf8ff);
  color: var(--brand-strong);
  font-size: 28px;
}

.login-brand strong,
.login-brand span {
  display: block;
}

.login-brand strong {
  font-size: 22px;
  color: var(--brand-strong);
}

.login-brand span,
.login-panel p {
  color: var(--muted);
}

.login-panel h1 {
  margin: 0 0 10px;
  font-size: 34px;
  color: var(--ink);
}

.login-panel p {
  margin: 0 0 30px;
}

.login-button {
  width: 100%;
  height: 46px;
}

@media (max-width: 860px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-panel {
    padding: 32px;
  }
}
</style>
