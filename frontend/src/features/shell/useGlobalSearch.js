import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { api } from '../../api/index.js';

export function useGlobalSearch(routeTo) {
  const globalKeyword = ref('');
  const searchPanelVisible = ref(false);
  const searchLoading = ref(false);
  const searchResults = ref([]);
  let searchTimer = 0;

  const searchTotal = computed(() => searchResults.value.length);

  watch(globalKeyword, () => {
    window.clearTimeout(searchTimer);
    searchTimer = window.setTimeout(loadSearchResults, 260);
  });

  onBeforeUnmount(() => {
    window.clearTimeout(searchTimer);
  });

  function handleSearchMouseEnter() {
    searchPanelVisible.value = true;
    loadSearchResults();
  }

  function handleSearchMouseLeave() {
    searchPanelVisible.value = false;
  }

  function openSearchPanel() {
    searchPanelVisible.value = true;
    loadSearchResults();
  }

  function handleSearchTyping(event) {
    globalKeyword.value = event.target.value;
    searchPanelVisible.value = true;
  }

  function clearSearch() {
    globalKeyword.value = '';
    searchResults.value = [];
  }

  async function loadSearchResults() {
    const keyword = globalKeyword.value.trim();
    if (!keyword) {
      searchResults.value = [];
      searchLoading.value = false;
      return;
    }

    searchLoading.value = true;
    try {
      const [people, reimbursements, drugs, diagnosis, services] = await Promise.all([
        api.searchPeople({ keyword, pageSize: 4 }),
        api.reimbursements({ keyword, pageSize: 4 }),
        api.searchCatalog({ category: 'drug', keyword, pageSize: 3 }),
        api.searchCatalog({ category: 'diagnosis', keyword, pageSize: 3 }),
        api.searchCatalog({ category: 'service', keyword, pageSize: 3 })
      ]);
      searchResults.value = [
        ...people.items.map((item) => ({
          type: 'person',
          typeLabel: '人员',
          key: item.personId,
          title: `${item.name} / ${item.personId}`,
          description: `${item.companyName || '无单位'} · ${item.personnelCategory || '未分类'}`,
          payload: item
        })),
        ...reimbursements.items.map((item) => ({
          type: 'reimbursement',
          typeLabel: '报销单',
          key: item.id,
          title: `${item.settlementNo} / ${item.personName}`,
          description: `${item.institutionName} · ${item.status}`,
          payload: item
        })),
        ...drugs.items.map((item) => catalogResult('药品', 'drugs', item)),
        ...diagnosis.items.map((item) => catalogResult('诊疗', 'diagnosisProjects', item)),
        ...services.items.map((item) => catalogResult('设施', 'serviceFacilities', item))
      ];
    } finally {
      searchLoading.value = false;
    }
  }

  function catalogResult(typeLabel, resource, item) {
    return {
      type: 'catalog',
      typeLabel,
      key: `${resource}-${item.code}`,
      title: `${item.name} / ${item.code}`,
      description: `${item.chargeCategory || '目录项目'} · ${item.chargeLevel || item.validFlag || ''}`,
      resource,
      payload: item
    };
  }

  function goSearch() {
    const first = searchResults.value[0];
    if (first) {
      selectSearchResult(first);
      return;
    }
    if (globalKeyword.value.trim()) {
      routeTo('/expense-query', { keyword: globalKeyword.value.trim() });
    }
  }

  function selectSearchResult(item) {
    searchPanelVisible.value = false;
    if (item.type === 'person' || item.type === 'reimbursement') {
      routeTo('/expense-query', { keyword: item.payload.personId });
      return;
    }
    routeTo(`/resources/${item.resource}`, { keyword: item.payload.code || item.payload.name });
  }

  return {
    globalKeyword,
    searchPanelVisible,
    searchLoading,
    searchResults,
    searchTotal,
    handleSearchMouseEnter,
    handleSearchMouseLeave,
    openSearchPanel,
    handleSearchTyping,
    clearSearch,
    goSearch,
    selectSearchResult
  };
}
