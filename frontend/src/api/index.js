import request from '../utils/request.js';

export const api = {
  dashboard: () => request.get('/dashboard'),
  dictionaries: () => request.get('/dictionaries'),
  dictionary: (type) => request.get(`/dictionaries/${encodeURIComponent(type)}`),
  schema: () => request.get('/schema'),
  listResource: (resource, params) => request.get(`/resources/${resource}`, { params }),
  createResource: (resource, data) => request.post(`/resources/${resource}`, data),
  batchCreateResource: (resource, data) => request.post(`/resources/${resource}/batch`, data),
  batchRemoveResource: (resource, data, config = {}) => request.post(`/resources/${resource}/batch-delete`, data, config),
  updateResource: (resource, id, data) => request.put(`/resources/${resource}/${encodeURIComponent(id)}`, data),
  removeResource: (resource, id) => request.delete(`/resources/${resource}/${encodeURIComponent(id)}`),
  searchCatalog: (params) => request.get('/catalog/search', { params }),
  searchPeople: (params) => request.get('/people/search', { params }),
  preSettle: (data) => request.post('/reimbursements/pre-settle', data),
  settle: (data) => request.post('/reimbursements/settle', data),
  reimbursements: (params) => request.get('/reimbursements', { params }),
  cancelReimbursement: (id, data = {}) => request.post(`/reimbursements/${encodeURIComponent(id)}/cancel`, data),
  personExpenses: (personId) => request.get(`/queries/person-expenses/${encodeURIComponent(personId)}`),
  importSources: () => request.post('/import/sources'),
  askAi: (data) => request.post('/ai/ask', data)
};
