import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import { api } from '../../api/index.js';
import { resourceConfigs } from '../../config/resources.js';
import {
  createEmptyResourceRow,
  excelFileName as buildExcelFileName,
  exportRowsToExcel as writeRowsToExcel,
  hasResourceRowValue,
  normalizeParsedRecord as normalizeResourceRecord,
  normalizeResourceRow,
  parseTableText as parseResourceTableText,
  readWorkbookFromArrayBuffer,
  rowsFromWorksheet as readRowsFromWorksheet,
  sampleValue as createSampleValue
} from './resourceExcel.js';

const departmentLabels = {
  settlement: '结算科',
  approval: '认定科',
  catalog: '信息维护科'
};

export function useResourceListView(route, router) {
  const rows = ref([]);
  const total = ref(0);
  const page = ref(1);
  const pageSize = ref(20);
  const keyword = ref('');
  const loading = ref(false);
  const saving = ref(false);
  const exporting = ref(false);
  const selectedRows = ref([]);
  const tableSize = ref('default');
  const fieldLimit = ref(9);
  const drawerVisible = ref(false);
  const editingId = ref('');
  const formSeed = ref({});
  const formRef = ref();
  const form = reactive({});
  const batchVisible = ref(false);
  const batchSaving = ref(false);
  const batchDeleting = ref(false);
  const batchMode = ref('table');
  const batchRows = ref([]);
  const batchText = ref('');
  const batchError = ref('');
  const excelInputRef = ref();

  const resource = computed(() => route.params.resource);
  const config = computed(() => resourceConfigs[resource.value] || resourceConfigs.drugs);
  const requiredFields = computed(() => config.value.fields.filter((field) => field.required));
  const visibleFields = computed(() => config.value.fields.slice(0, Math.min(fieldLimit.value, config.value.fields.length)));
  const drawerTitle = computed(() => `${editingId.value ? '编辑' : '新增'}${config.value.title}`);
  const drawerSize = computed(() => config.value.formWidth || '620px');
  const activeGlobalFilters = computed(() => {
    const filters = [];
    const department = queryValue('department');
    const workDate = queryValue('workDate');
    if (department) filters.push({ key: 'department', label: '科室', value: departmentLabels[department] || department });
    if (workDate) filters.push({ key: 'workDate', label: '业务日期', value: workDate });
    return filters;
  });
  const validBatchRows = computed(() => batchRows.value.filter(hasRowValue).map(normalizeBatchRow));
  const missingRequiredCount = computed(() => validBatchRows.value.filter((row) => (
    requiredFields.value.some((field) => String(row[field.prop] ?? '').trim() === '')
  )).length);
  const duplicateKeyCount = computed(() => {
    const idKey = config.value.idKey;
    const seen = new Set();
    let duplicates = 0;
    for (const row of validBatchRows.value) {
      const value = String(row[idKey] ?? '').trim();
      if (!value) continue;
      if (seen.has(value)) duplicates += 1;
      else seen.add(value);
    }
    return duplicates;
  });
  const batchPlaceholder = computed(() => {
    const labels = config.value.fields.map((field) => field.label).join('\t');
    const sample = config.value.fields.map(createSampleValue).join('\t');
    return `${labels}\n${sample}`;
  });
  const resourceMeters = computed(() => [
    {
      label: '总量',
      value: total.value,
      percent: Math.min(100, Math.max(8, total.value / Math.max(pageSize.value, 1) * 18)),
      tone: 'blue'
    },
    {
      label: '本页',
      value: rows.value.length,
      percent: Math.min(100, Math.max(8, rows.value.length / Math.max(pageSize.value, 1) * 100)),
      tone: 'green'
    },
    {
      label: '选中',
      value: selectedRows.value.length,
      percent: Math.min(100, Math.max(selectedRows.value.length ? 12 : 6, selectedRows.value.length / Math.max(rows.value.length, 1) * 100)),
      tone: 'orange'
    },
    {
      label: '字段',
      value: `${visibleFields.value.length}/${config.value.fields.length}`,
      percent: Math.min(100, Math.max(8, visibleFields.value.length / Math.max(config.value.fields.length, 1) * 100)),
      tone: 'purple'
    }
  ]);

  function queryValue(key) {
    const value = route.query[key];
    return Array.isArray(value) ? value[0] || '' : value || '';
  }

  function resetForm(row = {}, shouldRemember = true) {
    for (const key of Object.keys(form)) delete form[key];
    const seed = {};
    for (const field of config.value.fields) seed[field.prop] = row[field.prop] ?? field.defaultValue ?? '';
    for (const field of config.value.fields) form[field.prop] = seed[field.prop] ?? '';
    if (shouldRemember) formSeed.value = { ...seed };
  }

  function refillForm() {
    resetForm(formSeed.value, false);
    nextTick(() => formRef.value?.clearValidate());
  }

  function isFieldReadonly(field) {
    return Boolean(editingId.value && field.readonlyOnEdit);
  }

  function emptyBatchRow(source = {}) {
    return createEmptyResourceRow(config.value, source);
  }

  function hasRowValue(row) {
    return hasResourceRowValue(config.value, row);
  }

  function normalizeBatchRow(row) {
    return normalizeResourceRow(config.value, row);
  }

  async function load() {
    loading.value = true;
    try {
      const data = await api.listResource(resource.value, {
        keyword: keyword.value,
        department: queryValue('department'),
        workDate: queryValue('workDate'),
        page: page.value,
        pageSize: pageSize.value
      });
      rows.value = data.items;
      total.value = data.total;
      selectedRows.value = [];
    } finally {
      loading.value = false;
    }
  }

  function handleSelectionChange(selection) {
    selectedRows.value = selection;
  }

  function openCreate() {
    editingId.value = '';
    resetForm();
    drawerVisible.value = true;
    nextTick(() => formRef.value?.clearValidate());
  }

  function openBatch() {
    batchMode.value = 'table';
    batchText.value = '';
    resetBatchRows();
    batchVisible.value = true;
  }

  function triggerExcelImport() {
    if (!excelInputRef.value) return;
    excelInputRef.value.value = '';
    excelInputRef.value.click();
  }

  function resetBatchRows() {
    batchError.value = '';
    batchRows.value = [emptyBatchRow(), emptyBatchRow(), emptyBatchRow()];
  }

  function addBatchRow() {
    batchRows.value.push(emptyBatchRow());
  }

  function removeBatchRow(index) {
    batchRows.value.splice(index, 1);
    if (!batchRows.value.length) addBatchRow();
  }

  function openEdit(row) {
    editingId.value = row[config.value.idKey] || row.id;
    resetForm(row);
    drawerVisible.value = true;
  }

  async function save() {
    await formRef.value?.validate();
    saving.value = true;
    try {
      if (editingId.value) {
        await api.updateResource(resource.value, editingId.value, form);
        ElMessage.success('保存成功');
      } else {
        await api.createResource(resource.value, form);
        ElMessage.success('新增成功');
      }
      drawerVisible.value = false;
      load();
    } finally {
      saving.value = false;
    }
  }

  function normalizeParsedRecord(record) {
    return normalizeResourceRecord(config.value, record);
  }

  function rowsFromWorksheet(sheet) {
    return readRowsFromWorksheet(config.value, sheet);
  }

  async function handleExcelFile(event) {
    const [file] = event.target.files || [];
    if (!file) return;
    batchError.value = '';
    try {
      const buffer = await file.arrayBuffer();
      const workbook = readWorkbookFromArrayBuffer(buffer);
      const sheet = workbook.Sheets[workbook.SheetNames[0]];
      const parsedRows = rowsFromWorksheet(sheet);
      if (!parsedRows.length) {
        ElMessage.warning('Excel 中没有解析到有效数据，请确认第一行是字段名或中文列名');
        return;
      }
      batchRows.value = parsedRows;
      batchMode.value = 'table';
      batchVisible.value = true;
      ElMessage.success(`Excel 已解析 ${parsedRows.length} 条数据，请确认后保存`);
    } catch (error) {
      ElMessage.error(`Excel 导入失败：${error.message || '文件格式不正确'}`);
    } finally {
      event.target.value = '';
    }
  }

  function parseTableText(text) {
    return parseResourceTableText(config.value, text);
  }

  function parseBatchText() {
    batchError.value = '';
    const text = batchText.value.trim();
    if (!text) {
      batchError.value = '请先粘贴需要导入的数据';
      ElMessage.warning(batchError.value);
      return false;
    }
    try {
      let parsedRows = [];
      if (text.startsWith('[') || text.startsWith('{')) {
        const parsed = JSON.parse(text);
        const records = Array.isArray(parsed) ? parsed : Array.isArray(parsed.items) ? parsed.items : [parsed];
        parsedRows = records.map(normalizeParsedRecord);
      } else {
        parsedRows = parseTableText(text);
      }
      batchRows.value = parsedRows.filter(hasRowValue);
      if (!batchRows.value.length) {
        batchError.value = '没有解析到有效数据';
        ElMessage.warning(batchError.value);
        return false;
      }
      batchMode.value = 'table';
      ElMessage.success(`已解析 ${batchRows.value.length} 条数据，请确认后保存`);
      return true;
    } catch (error) {
      batchError.value = error.message || '解析失败';
      ElMessage.error(`解析失败：${batchError.value}`);
      return false;
    }
  }

  function validateBatchRows(items) {
    if (!items.length) {
      batchError.value = '请至少填写一条有效数据';
      return false;
    }
    const invalidIndex = items.findIndex((row) => requiredFields.value.some((field) => String(row[field.prop] ?? '').trim() === ''));
    if (invalidIndex >= 0) {
      const names = requiredFields.value.map((field) => field.label).join('、');
      batchError.value = `第 ${invalidIndex + 1} 条缺少必填字段：${names}`;
      return false;
    }
    if (duplicateKeyCount.value) {
      batchError.value = `存在 ${duplicateKeyCount.value} 条主键重复数据，请调整后再保存`;
      return false;
    }
    batchError.value = '';
    return true;
  }

  async function saveBatch() {
    if (batchMode.value === 'paste' && !parseBatchText()) return;
    const items = validBatchRows.value;
    if (!validateBatchRows(items)) {
      ElMessage.warning(batchError.value);
      return;
    }
    batchSaving.value = true;
    try {
      const result = await api.batchCreateResource(resource.value, { items });
      ElMessage.success(`批量新增成功：${result.created} 条`);
      batchVisible.value = false;
      page.value = 1;
      load();
    } finally {
      batchSaving.value = false;
    }
  }

  function exportRowsToExcel(items, filename) {
    writeRowsToExcel(config.value, items, filename);
  }

  function excelFileName(suffix) {
    return buildExcelFileName(config.value, suffix);
  }

  async function fetchExportRows() {
    const size = 200;
    let currentPage = 1;
    let items = [];
    let expectedTotal = 0;
    do {
      const data = await api.listResource(resource.value, {
        keyword: keyword.value,
        department: queryValue('department'),
        workDate: queryValue('workDate'),
        page: currentPage,
        pageSize: size
      });
      expectedTotal = data.total;
      items = items.concat(data.items);
      currentPage += 1;
    } while (items.length < expectedTotal);
    return items;
  }

  async function exportCurrentRows() {
    exporting.value = true;
    try {
      const items = await fetchExportRows();
      exportRowsToExcel(items, excelFileName('筛选结果'));
      ElMessage.success(`已导出 ${items.length} 条数据`);
    } finally {
      exporting.value = false;
    }
  }

  function exportBatchPreview() {
    const items = validBatchRows.value;
    if (!items.length) {
      ElMessage.warning('当前没有可导出的批量预览数据');
      return;
    }
    exportRowsToExcel(items, excelFileName('导入预览'));
  }

  async function copySelectedRows() {
    if (!selectedRows.value.length) return;
    const payload = selectedRows.value.map((row) => {
      const item = {};
      for (const field of config.value.fields) item[field.label] = row[field.prop] ?? '';
      return item;
    });
    try {
      await navigator.clipboard.writeText(JSON.stringify(payload, null, 2));
      ElMessage.success(`已复制 ${payload.length} 条选中数据`);
    } catch {
      ElMessage.warning('当前浏览器不允许写入剪贴板');
    }
  }

  function exportSelectedRows() {
    if (!selectedRows.value.length) return;
    exportRowsToExcel(selectedRows.value, excelFileName('选中数据'));
  }

  function exportTemplate() {
    const row = {};
    for (const field of config.value.fields) row[field.prop] = createSampleValue(field);
    exportRowsToExcel([row], excelFileName('导入模板'));
  }

  function rowId(row) {
    return row[config.value.idKey] || row.id;
  }

  async function remove(row) {
    const id = rowId(row);
    await api.removeResource(resource.value, id);
    ElMessage.success('删除成功');
    load();
  }

  async function removeSelectedRows() {
    const ids = [...new Set(selectedRows.value.map(rowId).filter(Boolean).map(String))];
    if (!ids.length) {
      ElMessage.warning('当前选中数据缺少可删除标识');
      return;
    }

    batchDeleting.value = true;
    try {
      let deleted = 0;
      try {
        const result = await api.batchRemoveResource(resource.value, { ids }, { silentError: true });
        deleted = Number(result?.deleted || ids.length);
      } catch (error) {
        const status = error?.response?.status;
        if (![404, 405].includes(status)) throw error;
        await Promise.all(ids.map((id) => api.removeResource(resource.value, id)));
        deleted = ids.length;
      }
      ElMessage.success(`已删除 ${deleted} 条选中数据`);
      selectedRows.value = [];
      const nextTotal = Math.max(0, total.value - deleted);
      const maxPage = Math.max(1, Math.ceil(nextTotal / pageSize.value));
      if (page.value > maxPage) page.value = maxPage;
      await load();
    } finally {
      batchDeleting.value = false;
    }
  }

  function clearGlobalFilter(key) {
    const query = { ...route.query };
    delete query[key];
    router.replace({ path: route.path, query });
  }

  function resetLocalFilters() {
    keyword.value = '';
    const query = { ...route.query };
    delete query.keyword;
    page.value = 1;
    router.replace({ path: route.path, query });
    load();
  }

  function syncResourceAssistState() {
    fieldLimit.value = Math.min(9, config.value.fields.length);
    selectedRows.value = [];
  }

  function handlePageRefresh() {
    load();
  }

  watch(
    () => [route.params.resource, route.query.keyword, route.query.department, route.query.workDate],
    () => {
      syncResourceAssistState();
      keyword.value = queryValue('keyword');
      page.value = 1;
      load();
    }
  );

  onMounted(() => {
    syncResourceAssistState();
    keyword.value = queryValue('keyword');
    load();
    window.addEventListener('mic-refresh-page', handlePageRefresh);
  });

  onBeforeUnmount(() => {
    window.removeEventListener('mic-refresh-page', handlePageRefresh);
  });

  return {
    activeGlobalFilters,
    addBatchRow,
    batchError,
    batchDeleting,
    batchMode,
    batchPlaceholder,
    batchRows,
    batchSaving,
    batchText,
    batchVisible,
    clearGlobalFilter,
    config,
    copySelectedRows,
    drawerTitle,
    drawerVisible,
    drawerSize,
    duplicateKeyCount,
    excelInputRef,
    exportBatchPreview,
    exportCurrentRows,
    exporting,
    exportSelectedRows,
    exportTemplate,
    fieldLimit,
    form,
    formRef,
    handleExcelFile,
    handleSelectionChange,
    isFieldReadonly,
    keyword,
    load,
    loading,
    missingRequiredCount,
    openBatch,
    openCreate,
    openEdit,
    page,
    pageSize,
    parseBatchText,
    remove,
    removeBatchRow,
    removeSelectedRows,
    refillForm,
    requiredFields,
    resourceMeters,
    resetBatchRows,
    resetLocalFilters,
    rows,
    save,
    saveBatch,
    saving,
    selectedRows,
    tableSize,
    triggerExcelImport,
    total,
    validBatchRows,
    visibleFields
  };
}
