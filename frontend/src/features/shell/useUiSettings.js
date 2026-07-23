import { onMounted, reactive } from 'vue';
import { ElMessage } from 'element-plus';

const UI_SETTINGS_KEY = 'mic_ui_settings';

const themes = {
  blue: {
    brand: '#54b8f2',
    strong: '#329de4',
    soft: '#ecf8ff',
    light3: '#8bd0f6',
    light5: '#aae0f9',
    light7: '#caedfb',
    light9: '#eef9ff'
  },
  green: {
    brand: '#63c56d',
    strong: '#3fa75b',
    soft: '#eefaf1',
    light3: '#8bd394',
    light5: '#aee2b5',
    light7: '#d0efd4',
    light9: '#f0fbf2'
  },
  purple: {
    brand: '#7b6fe8',
    strong: '#6254d9',
    soft: '#f1f0ff',
    light3: '#9d94ef',
    light5: '#bbb5f4',
    light7: '#d8d5fa',
    light9: '#f4f3ff'
  }
};

export const themeOptions = [
  { label: '蓝色', value: 'blue', color: '#54b8f2' },
  { label: '绿色', value: 'green', color: '#63c56d' },
  { label: '紫色', value: 'purple', color: '#7b6fe8' }
];

export function useUiSettings() {
  const uiSettings = reactive({
    compact: false,
    highlightRequired: true,
    theme: 'blue',
    fontScale: 100
  });

  function restoreSettings() {
    const saved = localStorage.getItem(UI_SETTINGS_KEY);
    if (!saved) return;
    try {
      const parsed = JSON.parse(saved);
      for (const key of ['compact', 'highlightRequired', 'theme', 'fontScale']) {
        if (Object.prototype.hasOwnProperty.call(parsed, key)) uiSettings[key] = parsed[key];
      }
    } catch {
      localStorage.removeItem(UI_SETTINGS_KEY);
    }
  }

  function applySettings() {
    const theme = themes[uiSettings.theme] || themes.blue;
    document.documentElement.style.setProperty('--brand', theme.brand);
    document.documentElement.style.setProperty('--brand-strong', theme.strong);
    document.documentElement.style.setProperty('--brand-soft', theme.soft);
    document.documentElement.style.setProperty('--el-color-primary', theme.strong);
    document.documentElement.style.setProperty('--el-color-primary-dark-2', theme.strong);
    document.documentElement.style.setProperty('--el-color-primary-light-3', theme.light3);
    document.documentElement.style.setProperty('--el-color-primary-light-5', theme.light5);
    document.documentElement.style.setProperty('--el-color-primary-light-7', theme.light7);
    document.documentElement.style.setProperty('--el-color-primary-light-9', theme.light9);
    document.documentElement.style.fontSize = `${uiSettings.fontScale}%`;
    document.body.classList.toggle('compact-mode', uiSettings.compact);
    document.body.classList.toggle('highlight-required', uiSettings.highlightRequired);
    document.body.dataset.theme = uiSettings.theme;
    delete document.body.dataset.language;
    document.documentElement.lang = 'zh-CN';
    localStorage.setItem(UI_SETTINGS_KEY, JSON.stringify(uiSettings));
  }

  function setTheme(theme) {
    uiSettings.theme = theme;
    applySettings();
    const label = themeOptions.find((option) => option.value === theme)?.label || '默认';
    ElMessage.success(`已切换为${label}主题`);
  }

  onMounted(() => {
    restoreSettings();
    applySettings();
  });

  return {
    uiSettings,
    themeOptions,
    setTheme,
    applySettings
  };
}
