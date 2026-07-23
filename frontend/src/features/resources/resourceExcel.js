import * as XLSX from 'xlsx';

export function createEmptyResourceRow(config, source = {}) {
  const row = {};
  for (const field of config.fields) row[field.prop] = source[field.prop] ?? '';
  return row;
}

export function hasResourceRowValue(config, row) {
  return config.fields.some((field) => {
    const value = row[field.prop];
    if (field.type === 'number') return value !== undefined && value !== null && value !== '' && Number(value) !== 0;
    return value !== undefined && value !== null && String(value).trim() !== '';
  });
}

export function normalizeResourceRow(config, row) {
  const item = {};
  for (const field of config.fields) {
    const value = normalizeFieldValue(field, row[field.prop]);
    if (field.type === 'number' && value !== '' && value !== null && value !== undefined) {
      item[field.prop] = Number(value);
    } else {
      item[field.prop] = value ?? '';
    }
  }
  return item;
}

export function normalizeFieldValue(field, value) {
  if (value instanceof Date) return value.toISOString().slice(0, 10);
  if (value === undefined || value === null) return '';
  if (field.type === 'date' && typeof value === 'number') {
    const date = XLSX.SSF.parse_date_code(value);
    if (date) {
      return `${date.y}-${String(date.m).padStart(2, '0')}-${String(date.d).padStart(2, '0')}`;
    }
  }
  if (field.type === 'number') return value === '' ? '' : Number(value);
  if (field.options?.length) return normalizeOptionValue(field, value);
  return String(value).trim();
}

export function normalizeOptionValue(field, value) {
  const text = String(value ?? '').trim();
  if (!text) return '';
  const cleanText = normalizeColumnKey(text);
  const match = field.options.find((option) => {
    const optionValue = option.value ?? option;
    const optionLabel = option.label ?? optionValue;
    return normalizeColumnKey(optionValue) === cleanText || normalizeColumnKey(optionLabel) === cleanText;
  });
  return match ? match.value ?? match : text;
}

export function sampleValue(field) {
  if (field.type === 'number') return '100';
  if (field.type === 'date') return '2026-07-18';
  if (field.options?.length) return field.options[0];
  if (field.required) return `${field.label}示例`;
  return '';
}

export function fieldForKey(config, key) {
  const cleanKey = normalizeColumnKey(key);
  return config.fields.find((field) => (
    normalizeColumnKey(field.prop) === cleanKey ||
    normalizeColumnKey(field.label) === cleanKey ||
    (field.aliases || []).some((alias) => normalizeColumnKey(alias) === cleanKey)
  ));
}

export function normalizeColumnKey(key) {
  return String(key || '').trim().replace(/\s+/g, '').toLowerCase();
}

export function splitDelimitedLine(line, delimiter) {
  const cells = [];
  let current = '';
  let quoted = false;
  for (let index = 0; index < line.length; index += 1) {
    const char = line[index];
    const next = line[index + 1];
    if (char === '"' && quoted && next === '"') {
      current += '"';
      index += 1;
    } else if (char === '"') {
      quoted = !quoted;
    } else if (char === delimiter && !quoted) {
      cells.push(current.trim());
      current = '';
    } else {
      current += char;
    }
  }
  cells.push(current.trim());
  return cells;
}

export function normalizeParsedRecord(config, record) {
  const row = createEmptyResourceRow(config);
  for (const [key, value] of Object.entries(record || {})) {
    const field = fieldForKey(config, key);
    if (field) row[field.prop] = normalizeFieldValue(field, value);
  }
  return row;
}

export function rowsFromWorksheet(config, sheet) {
  const rows = XLSX.utils.sheet_to_json(sheet, { defval: '', raw: true });
  if (rows.length) {
    return rows
      .map((record) => normalizeParsedRecord(config, record))
      .filter((row) => hasResourceRowValue(config, row));
  }

  const matrix = XLSX.utils.sheet_to_json(sheet, { header: 1, defval: '', raw: true });
  const [header = [], ...body] = matrix;
  const fieldOrder = header.map((key) => fieldForKey(config, key));
  return body.map((cells) => {
    const row = createEmptyResourceRow(config);
    fieldOrder.forEach((field, index) => {
      if (field) row[field.prop] = normalizeFieldValue(field, cells[index]);
    });
    return row;
  }).filter((row) => hasResourceRowValue(config, row));
}

export function parseTableText(config, text) {
  const lines = text.split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
  if (!lines.length) return [];
  const delimiter = lines[0].includes('\t') ? '\t' : ',';
  const table = lines.map((line) => splitDelimitedLine(line, delimiter));
  const headerFields = table[0].map((key) => fieldForKey(config, key));
  const hasHeader = headerFields.some(Boolean);
  const fieldOrder = hasHeader ? headerFields : config.fields;
  const dataRows = hasHeader ? table.slice(1) : table;
  return dataRows.map((cells) => {
    const row = createEmptyResourceRow(config);
    fieldOrder.forEach((field, index) => {
      if (field) row[field.prop] = cells[index] ?? '';
    });
    return row;
  });
}

export function exportRowsToExcel(config, items, filename) {
  const labels = config.fields.map((field) => field.label);
  const body = items.map((item) => config.fields.map((field) => item[field.prop] ?? ''));
  const sheet = XLSX.utils.aoa_to_sheet([labels, ...body]);
  sheet['!cols'] = config.fields.map((field) => ({
    wch: Math.max(12, Math.min(30, Number(field.width || 140) / 8))
  }));
  const workbook = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(workbook, sheet, config.title.slice(0, 31));
  XLSX.writeFile(workbook, filename);
}

export function excelFileName(config, suffix) {
  const date = new Date().toISOString().slice(0, 10);
  return `${config.title}-${suffix}-${date}.xlsx`.replace(/[\\/:*?"<>|]/g, '_');
}

export function readWorkbookFromArrayBuffer(buffer) {
  return XLSX.read(buffer, { type: 'array', cellDates: true });
}
