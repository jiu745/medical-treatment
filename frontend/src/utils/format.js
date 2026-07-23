export function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
}

export function formatDateTime(date) {
  return date.toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  });
}

export function sampleRows(rows, fields) {
  const text = rows
    .slice(0, 3)
    .map((row) => fields.map((field) => row[field]).filter(Boolean).join('/'))
    .filter(Boolean)
    .join('，');
  return text || '暂无样例';
}
