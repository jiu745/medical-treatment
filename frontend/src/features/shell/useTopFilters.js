import { onMounted, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';

export function queryValue(route, key) {
  const value = route.query[key];
  return Array.isArray(value) ? value[0] || '' : value || '';
}

export function useTopFilters(route, router) {
  const workDate = ref('');

  function syncTopFiltersToRoute() {
    const query = { ...route.query };
    if (workDate.value) query.workDate = workDate.value;
    else delete query.workDate;

    const sameDate = (query.workDate || '') === queryValue(route, 'workDate');
    if (sameDate) return;
    router.replace({ path: route.path, query });
  }

  function routeTo(path, query) {
    const nextQuery = { ...(query || {}) };
    if (workDate.value) nextQuery.workDate = workDate.value;
    router.push({ path, query: nextQuery });
  }

  watch(workDate, (value, oldValue) => {
    syncTopFiltersToRoute();
    if (value !== oldValue) {
      ElMessage.success(value ? `已按业务日期 ${value} 筛选` : '已清除业务日期筛选');
    }
  });

  watch(
    () => [route.query.workDate],
    () => {
      const date = queryValue(route, 'workDate');
      if (date !== workDate.value) workDate.value = date;
    }
  );

  onMounted(() => {
    workDate.value = queryValue(route, 'workDate');
  });

  return {
    workDate,
    routeTo
  };
}
