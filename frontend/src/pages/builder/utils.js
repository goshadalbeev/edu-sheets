import { nextId } from '../../shared/store';

export const NUMERIC_GRADING = new Set(['POINTS', 'HUNDRED_POINT', 'FIVE_POINT', 'PERCENTAGE']);

export function isNumericGrading(column) {
  if (!column) return false;
  if (column.kind === 'EXTRA_FIELD') {
    return ['INTEGER', 'DOUBLE'].includes(column.config?.dataType);
  }
  return NUMERIC_GRADING.has(column.gradingMethod);
}

export function isValidIndicatorSource(column, indicatorType, config = {}) {
  if (!column) return false;
  if (indicatorType === 'ADMISSION') {
    if (column.kind === 'INDICATOR') return true;
    const rule = config.admissionRule || 'ALL_REQUIRED_PASSED';
    if (rule === 'MIN_ATTENDANCE') return column.kind === 'LESSON';
    return column.kind === 'CONTROL' && isNumericGrading(column);
  }
  const preset = INDICATOR_MATRIX[indicatorType];
  if (!preset) return false;
  return preset.allowedSourceKinds.includes(column.kind)
    && (!preset.requiresNumericSources || isNumericGrading(column));
}

export const INDICATOR_MATRIX = {
  TOTAL_SCORE: {
    allowedAggregations: ['SUM', 'WEIGHTED_AVERAGE'],
    defaultAggregation: 'SUM',
    allowedSourceKinds: ['CONTROL'],
    requiredFields: ['sourceColumnIds'],
    defaultGradingMethod: 'POINTS',
    requiresNumericSources: true,
  },
  AVERAGE_SCORE: {
    allowedAggregations: ['AVERAGE', 'WEIGHTED_AVERAGE'],
    defaultAggregation: 'AVERAGE',
    allowedSourceKinds: ['CONTROL'],
    requiredFields: ['sourceColumnIds'],
    defaultGradingMethod: 'POINTS',
    requiresNumericSources: true,
  },
  ADMISSION: {
    allowedAggregations: ['ALL_REQUIRED_PASSED', 'MIN_COUNT', 'MIN_TOTAL_SCORE', 'MIN_ATTENDANCE'],
    defaultAggregation: 'ALL_REQUIRED_PASSED',
    allowedSourceKinds: ['CONTROL', 'LESSON', 'INDICATOR'],
    requiredFields: ['admissionRule', 'sourceColumnIds'],
    defaultGradingMethod: 'PASS_FAIL',
  },
  SEMESTER_GRADE: {
    allowedAggregations: ['SCALE_MAPPING', 'CUSTOM'],
    defaultAggregation: 'SCALE_MAPPING',
    allowedSourceKinds: ['CONTROL', 'INDICATOR'],
    requiredFields: ['scaleMapping'],
    defaultGradingMethod: 'FIVE_POINT',
    requiresNumericSources: true,
  },
  ATTENDANCE_RATE: {
    allowedAggregations: ['PERCENTAGE'],
    defaultAggregation: 'PERCENTAGE',
    allowedSourceKinds: ['LESSON'],
    requiredFields: ['sourceColumnIds', 'presentValues'],
    defaultGradingMethod: 'PERCENTAGE',
  },
  CUSTOM: {
    allowedAggregations: ['CUSTOM'],
    defaultAggregation: 'CUSTOM',
    allowedSourceKinds: ['CONTROL', 'LESSON', 'INDICATOR', 'EXTRA_FIELD', 'SYSTEM'],
    requiredFields: ['expression', 'dependencyColumnIds'],
    defaultGradingMethod: null,
  },
};

export const ADMISSION_RULE_TO_AGGREGATION = {
  ALL_REQUIRED_PASSED: 'ALL_REQUIRED_PASSED',
  MIN_COUNT: 'MIN_COUNT',
  MIN_TOTAL_SCORE: 'MIN_TOTAL_SCORE',
  MIN_ATTENDANCE: 'MIN_ATTENDANCE',
};

export const DEFAULT_PRESENT_VALUES = ['PRESENT'];

export function getIndicatorPreset(indicatorType) {
  return INDICATOR_MATRIX[indicatorType] || null;
}

export function getAllowedAggregations(indicatorType) {
  return INDICATOR_MATRIX[indicatorType]?.allowedAggregations || [];
}

export function getAllowedSourceKinds(indicatorType) {
  return INDICATOR_MATRIX[indicatorType]?.allowedSourceKinds || [];
}

export function buildDefaultIndicatorConfig(indicatorType = 'TOTAL_SCORE') {
  const preset = INDICATOR_MATRIX[indicatorType] || INDICATOR_MATRIX.TOTAL_SCORE;
  return {
    indicatorType,
    aggregationType: preset.defaultAggregation,
    sourceColumnIds: [],
    sourceIndicatorId: null,
    rounding: 'ROUND',
    admissionRule: indicatorType === 'ADMISSION' ? 'ALL_REQUIRED_PASSED' : null,
    threshold: null,
    presentValues: indicatorType === 'ATTENDANCE_RATE' ? [...DEFAULT_PRESENT_VALUES] : null,
    scaleMapping: indicatorType === 'SEMESTER_GRADE'
      ? [
        { from: 0, to: 59, grade: 2 },
        { from: 60, to: 74, grade: 3 },
        { from: 75, to: 89, grade: 4 },
        { from: 90, to: 100, grade: 5 },
      ]
      : null,
    expression: indicatorType === 'CUSTOM' ? '' : null,
    dependencyColumnIds: indicatorType === 'CUSTOM' ? [] : null,
    colorMode: 'AUTO',
    colorThresholds: null,
  };
}

export function validateIndicatorConfig(config, sheet, allSheets = null) {
  const errors = [];
  const push = (field, message) => errors.push({ field, message });
  const c = config || {};

  const indicatorType = c.indicatorType;
  if (!indicatorType) {
    push('indicatorType', 'Не выбран тип показателя');
    return errors;
  }
  const preset = INDICATOR_MATRIX[indicatorType];
  if (!preset) {
    push('indicatorType', `Неизвестный тип показателя: ${indicatorType}`);
    return errors;
  }

  if (!c.aggregationType) {
    push('aggregationType', 'Не выбрана агрегация');
  } else if (!preset.allowedAggregations.includes(c.aggregationType)) {
    push('aggregationType', `Агрегация ${c.aggregationType} недопустима для показателя ${indicatorType}`);
  }

  const pool = allSheets ? allSheets.flatMap((s) => s.columns || []) : (sheet?.columns || []);
  const columnsById = new Map(pool.map((col) => [Number(col.id), col]));
  const sourceIds = Array.isArray(c.sourceColumnIds) ? c.sourceColumnIds : [];
  sourceIds.forEach((id) => {
    const col = columnsById.get(Number(id));
    if (!col) {
      push('sourceColumnIds', `Источник id=${id} не найден`);
      return;
    }
    if (!isValidIndicatorSource(col, indicatorType, c)) {
      push('sourceColumnIds', `Источник «${col.title}» (${col.kind}) не подходит для показателя ${indicatorType}`);
    }
  });

  if (preset.requiresNumericSources) {
    sourceIds.forEach((id) => {
      const col = columnsById.get(Number(id));
      if (col && !isNumericGrading(col)) {
        push('sourceColumnIds', `Источник «${col.title}» — нечисловая шкала (${col.gradingMethod || col.kind}). Используйте числовой источник (баллы, проценты или 5/100-балльная)`);
      }
    });
  }

  switch (indicatorType) {
    case 'TOTAL_SCORE':
    case 'AVERAGE_SCORE':
      if (sourceIds.length === 0) push('sourceColumnIds', 'Нужен хотя бы один источник (CONTROL)');
      break;
    case 'ADMISSION': {
      if (sourceIds.length === 0) push('sourceColumnIds', 'Нужен хотя бы один источник');
      const rule = c.admissionRule;
      if (!rule) push('admissionRule', 'Не выбрано правило допуска');
      else {
        const expectedAgg = ADMISSION_RULE_TO_AGGREGATION[rule];
        if (expectedAgg && c.aggregationType !== expectedAgg) {
          push('aggregationType', `Правило ${rule} требует aggregationType=${expectedAgg}`);
        }
        if (rule !== 'ALL_REQUIRED_PASSED' && (c.threshold == null || Number.isNaN(Number(c.threshold)))) {
          push('threshold', 'Для этого правила нужен числовой порог');
        }
      }
      break;
    }
    case 'SEMESTER_GRADE': {
      if (sourceIds.length === 0) {
        push('sourceColumnIds', 'Нужен хотя бы один источник');
      }
      if (c.aggregationType === 'SCALE_MAPPING') {
        const mapping = Array.isArray(c.scaleMapping) ? c.scaleMapping : [];
        if (mapping.length === 0) {
          push('scaleMapping', 'Нужен хотя бы один диапазон шкалы');
        }
        mapping.forEach((row, idx) => {
          if (row == null || row.from == null || row.to == null || row.grade == null) {
            push('scaleMapping', `Диапазон #${idx + 1}: обязательны from, to, grade`);
          }
        });
      } else if (c.aggregationType === 'CUSTOM') {
        if (!String(c.expression || '').trim()) {
          push('expression', 'Для CUSTOM-шкалы нужно выражение');
        }
      }
      break;
    }
    case 'ATTENDANCE_RATE':
      if (sourceIds.length === 0) push('sourceColumnIds', 'Нужно выбрать занятия-источники (LESSON)');
      const pv = Array.isArray(c.presentValues) ? c.presentValues : [];
      if (pv.length === 0) push('presentValues', 'Выберите значение, считающееся «присутствовал»');
      if (pv.length > 1) push('presentValues', 'Ожидается ровно одно значение');
      break;
    case 'CUSTOM':
      if (!String(c.expression || '').trim()) push('expression', 'Пустое выражение');
      if (!Array.isArray(c.dependencyColumnIds) || c.dependencyColumnIds.length === 0) {
        push('dependencyColumnIds', 'Нужно указать зависимости');
      } else {
        c.dependencyColumnIds.forEach((id) => {
          const col = columnsById.get(Number(id));
          if (!col) {
            push('dependencyColumnIds', `Зависимость id=${id} не найдена`);
          } else if (col.kind === 'SYSTEM') {
            push('dependencyColumnIds', `Системная колонка «${col.title}» не может быть зависимостью формулы`);
          }
        });
      }
      break;
    default:
      break;
  }
  return errors;
}

export const LESSON_PRESENT_HINTS = ['PRESENT', 'true', '+', '1', 'OK', '✓'];

export function evaluateIndicator(config, ctx = {}) {
  const warnings = [];
  if (!config || !config.indicatorType) {
    return { value: null, display: null, warnings: ['indicatorType not set'] };
  }
  const preset = INDICATOR_MATRIX[config.indicatorType];
  if (!preset) {
    return { value: null, display: null, warnings: [`unknown indicatorType=${config.indicatorType}`] };
  }

  const readNumber = (raw) => {
    if (raw == null || raw === '') return null;
    const n = Number(raw);
    return Number.isFinite(n) ? n : null;
  };
  const getAt = (mapOrObj, key) => {
    if (!mapOrObj) return undefined;
    return typeof mapOrObj.get === 'function' ? mapOrObj.get(Number(key)) : mapOrObj[key];
  };

  const sources = (config.sourceColumnIds || []).map((id) => ({
    columnId: Number(id),
    value: readNumber(getAt(ctx.sourceValues, id)),
    rawString: getAt(ctx.sourceValues, id),
    meta: getAt(ctx.sourceMeta, id) || {},
  }));

  const aggregation = config.aggregationType;
  const applyRounding = (v) => {
    if (v == null) return v;
    switch (config.rounding) {
      case 'ROUND': return Math.round(v);
      case 'FLOOR': return Math.floor(v);
      case 'CEILING': return Math.ceil(v);
      default: return v;
    }
  };
  const makeNumeric = (v) => ({ value: applyRounding(v), display: String(applyRounding(v)), warnings });

  const evaluateCustomExpression = () => {
    const expression = String(config.expression || '').trim();
    if (!expression) {
      warnings.push('CUSTOM: expression пустой');
      return { value: null, display: '—', warnings };
    }

    const num = (v) => {
      if (v == null || v === '') return 0;
      const n = Number(v);
      return Number.isFinite(n) ? n : 0;
    };
    const val = (id) => {
      const raw = getAt(ctx.sourceValues, id) ?? getAt(ctx.indicatorValues, id);
      const n = Number(raw);
      return Number.isFinite(n) ? n : raw;
    };

    const fns = {
      SUM: (...args) => args.flat().reduce((acc, x) => acc + num(x), 0),
      AVG: (...args) => {
        const vals = args.flat().map(num);
        return vals.length ? vals.reduce((acc, x) => acc + x, 0) / vals.length : 0;
      },
      AVERAGE: (...args) => {
        const vals = args.flat().map(num);
        return vals.length ? vals.reduce((acc, x) => acc + x, 0) / vals.length : 0;
      },
      MIN: (...args) => Math.min(...args.flat().map(num)),
      MAX: (...args) => Math.max(...args.flat().map(num)),
      COUNT: (...args) => args.flat().filter((x) => Number.isFinite(Number(x))).length,
      COUNTA: (...args) => args.flat().filter((x) => x != null && x !== '').length,
      ROUND: (x, digits = 0) => {
        const m = 10 ** num(digits);
        return Math.round(num(x) * m) / m;
      },
      ROUNDUP: (x, digits = 0) => {
        const m = 10 ** num(digits);
        return Math.ceil(num(x) * m) / m;
      },
      ROUNDDOWN: (x, digits = 0) => {
        const m = 10 ** num(digits);
        return Math.floor(num(x) * m) / m;
      },
      FLOOR: (x) => Math.floor(num(x)),
      CEILING: (x) => Math.ceil(num(x)),
      ABS: (x) => Math.abs(num(x)),
      INT: (x) => Math.trunc(num(x)),
      TRUNC: (x) => Math.trunc(num(x)),
      MOD: (x, y) => num(x) % num(y),
      POWER: (x, y) => num(x) ** num(y),
      SQRT: (x) => Math.sqrt(num(x)),
      IF: (cond, whenTrue, whenFalse) => (cond ? whenTrue : whenFalse),
      AND: (...args) => args.every(Boolean),
      OR: (...args) => args.some(Boolean),
      NOT: (x) => !x,
    };

    const jsExpr = expression.replace(/\{(\d+)\}/g, (_, id) => `__val(${id})`);
    const withoutStrings = jsExpr.replace(/"(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'/g, '""');
    if (/[;{}[\]`]/.test(withoutStrings)) {
      warnings.push('CUSTOM: выражение содержит неподдерживаемые символы');
      return { value: null, display: '—', warnings };
    }
    const allowedIdentifiers = new Set([...Object.keys(fns), '__val', 'TRUE', 'FALSE', 'true', 'false']);
    const identifiers = withoutStrings.match(/\b[A-Za-z_][A-Za-z0-9_]*\b/g) || [];
    const unknown = identifiers.filter((name) => !allowedIdentifiers.has(name));
    if (unknown.length > 0) {
      warnings.push(`CUSTOM: неизвестные идентификаторы: ${[...new Set(unknown)].join(', ')}`);
      return { value: null, display: '—', warnings };
    }

    try {
      const names = Object.keys(fns);
      const fn = new Function('__val', ...names, 'TRUE', 'FALSE', `return (${jsExpr});`);
      const raw = fn(val, ...names.map((name) => fns[name]), true, false);
      const value = Number.isFinite(Number(raw)) ? applyRounding(Number(raw)) : raw;
      return { value, display: value == null ? '—' : String(value), warnings };
    } catch (e) {
      warnings.push(`CUSTOM: ошибка выражения (${e.message})`);
      return { value: null, display: '—', warnings };
    }
  };

  const weightedAverage = () => {
    const totalWeight = sources.reduce((acc, s) => acc + (Number(s.meta.weight) || 0), 0);
    if (totalWeight === 0) {
      warnings.push('WEIGHTED_AVERAGE: суммарный вес = 0');
      return { value: null, display: null, warnings };
    }
    const weighted = sources.reduce((acc, s) => acc + ((s.value ?? 0) * (Number(s.meta.weight) || 0)), 0);
    return makeNumeric(weighted / totalWeight);
  };

  switch (config.indicatorType) {
    case 'TOTAL_SCORE': {
      if (aggregation === 'SUM') return makeNumeric(sources.reduce((a, s) => a + (s.value ?? 0), 0));
      if (aggregation === 'WEIGHTED_AVERAGE') return weightedAverage();
      warnings.push(`TOTAL_SCORE: неподдерживаемая агрегация ${aggregation}`);
      return { value: null, display: null, warnings };
    }
    case 'AVERAGE_SCORE': {
      const vals = sources.filter((s) => s.value != null);
      if (vals.length === 0) { warnings.push('AVERAGE_SCORE: нет значений'); return { value: null, display: null, warnings }; }
      if (aggregation === 'AVERAGE') return makeNumeric(vals.reduce((a, s) => a + s.value, 0) / vals.length);
      if (aggregation === 'WEIGHTED_AVERAGE') return weightedAverage();
      warnings.push(`AVERAGE_SCORE: неподдерживаемая агрегация ${aggregation}`);
      return { value: null, display: null, warnings };
    }
    case 'ADMISSION': {
      const rule = config.admissionRule;
      const threshold = Number(config.threshold);
      let pass = false;
      let factValue = null;
      if (rule === 'ALL_REQUIRED_PASSED') {
        const requiredSources = sources.filter((s) => s.meta.required !== false);
        pass = requiredSources.length > 0 && requiredSources.every((s) => {
          const minScore = Number(s.meta.minScore) || 0;
          return (s.value ?? -Infinity) >= minScore;
        });
      } else if (rule === 'MIN_COUNT') {
        const passed = sources.filter((s) => {
          const minScore = Number(s.meta.minScore) || 0;
          return (s.value ?? -Infinity) >= minScore;
        }).length;
        factValue = passed;
        pass = passed >= threshold;
      } else if (rule === 'MIN_TOTAL_SCORE') {
        const total = sources.reduce((a, s) => a + (s.value ?? 0), 0);
        factValue = total;
        pass = total >= threshold;
      } else if (rule === 'MIN_ATTENDANCE') {
        const allIndicators = sources.length > 0 && sources.every((s) => s.meta.kind === 'INDICATOR');
        if (allIndicators) {
          const avg = sources.reduce((a, s) => a + (s.value ?? 0), 0) / sources.length;
          factValue = avg;
          pass = avg >= threshold;
        } else {
          const present = (config.presentValues || DEFAULT_PRESENT_VALUES);
          let visited = sources.filter((s) => s.rawString != null && present.includes(String(s.rawString))).length;
          if (visited === 0) {
            visited = sources.filter((s) => s.rawString != null && LESSON_PRESENT_HINTS.includes(String(s.rawString))).length;
          }
          const percent = sources.length === 0 ? 0 : (visited / sources.length) * 100;
          factValue = percent;
          pass = percent >= threshold;
        }
      } else {
        warnings.push('ADMISSION: admissionRule не задан');
      }
      return {
        value: pass ? 1 : 0,
        display: pass ? 'Допущен' : 'Не допущен',
        warnings,
        factValue,
        threshold: Number.isFinite(threshold) ? threshold : null,
      };
    }
    case 'SEMESTER_GRADE': {
      const base = config.sourceIndicatorId != null
        ? readNumber(getAt(ctx.indicatorValues, config.sourceIndicatorId))
        : sources.reduce((a, s) => a + (s.value ?? 0), 0);
      if (aggregation === 'SCALE_MAPPING') {
        if (base == null) { warnings.push('SEMESTER_GRADE: база null'); return { value: null, display: '—', warnings }; }
        const mapping = Array.isArray(config.scaleMapping) ? config.scaleMapping : [];
        const match = mapping.find((row) => base >= Number(row.from) && base <= Number(row.to));
        if (!match) { warnings.push(`SEMESTER_GRADE: база=${base} не попала в диапазоны`); return { value: null, display: '—', warnings }; }
        const numeric = readNumber(match.grade);
        return { value: numeric, display: String(match.grade), warnings };
      }
      return evaluateCustomExpression();
    }
    case 'ATTENDANCE_RATE': {
      if (sources.length === 0) return { value: null, display: '—', warnings: ['ATTENDANCE_RATE: нет занятий'] };
      const present = config.presentValues || DEFAULT_PRESENT_VALUES;
      let visited = sources.filter((s) => s.rawString != null && present.includes(String(s.rawString))).length;
      if (visited === 0) {
        visited = sources.filter((s) => s.rawString != null && LESSON_PRESENT_HINTS.includes(String(s.rawString))).length;
      }
      const percent = (visited / sources.length) * 100;
      const rounded = applyRounding(percent);
      return { value: rounded, display: `${rounded.toFixed(1)}%`, warnings };
    }
    case 'CUSTOM':
      return evaluateCustomExpression();
    default:
      return { value: null, display: null, warnings: [`unknown indicatorType=${config.indicatorType}`] };
  }
}

export const STUDENT_PROFILES = [
  { name: 'Иванов И. И.',       passRate: 1.0, avgScore: 0.96, present: true,  label: 'отличник' },
  { name: 'Петрова А. С.',      passRate: 1.0, avgScore: 0.82, present: true,  label: 'хорошист' },
  { name: 'Смирнов Д. А.',      passRate: 1.0, avgScore: 0.74, present: true,  label: 'хорошист' },
  { name: 'Кузнецова М. А.',    passRate: 0.9, avgScore: 0.62, present: true,  label: 'троечник' },
  { name: 'Сидоров М. О.',      passRate: 0.8, avgScore: 0.52, present: true,  label: 'на грани' },
  { name: 'Орлов К. В.',        passRate: 0.5, avgScore: 0.42, present: true,  label: 'должник' },
  { name: 'Васильева Е. Н.',    passRate: 0.3, avgScore: 0.30, present: false, label: 'прогульщик' },
  { name: 'Николаев П. Р.',     passRate: 0.0, avgScore: 0.00, present: false, label: 'отсутствующий' },
];

const LESSON_ABSENT_HINTS  = ['ABSENT', 'false', '-', '0', 'NO'];

function pickLessonDropdownValue(profile, options) {
  if (!options?.length) return '';
  const find = (hints) => options.find(
    (o) => hints.some((h) => String(h).toLowerCase() === String(o.value).toLowerCase()),
  );
  if (!profile.present) {
    return (find(LESSON_ABSENT_HINTS) || options[options.length - 1]).value;
  }
  if (profile.passRate < 0.5) {
    const fallback = options.find((o) => ['LATE', 'EXCUSED'].includes(String(o.value)))
      || find(LESSON_ABSENT_HINTS)
      || options[options.length - 1];
    return fallback.value;
  }
  return (find(LESSON_PRESENT_HINTS) || options[0]).value;
}

export function generateMockValue(column, profile, { validation } = {}) {
  if (!column || !profile) return '';

  if (validation?.inputType === 'DROPDOWN' || validation?.inputType === 'MULTI_SELECT') {
    if (column.kind === 'LESSON') {
      return pickLessonDropdownValue(profile, validation.options || []);
    }
    const opts = validation.options || [];
    if (opts.length) {
      if (column.gradingMethod === 'PASS_FAIL') {
        return profile.passRate >= 0.5 ? opts[0].value : opts[opts.length - 1].value;
      }
      const idx = Math.floor(profile.avgScore * (opts.length - 1) + 0.0001);
      return opts[Math.max(0, Math.min(opts.length - 1, idx))].value;
    }
  }

  switch (column.kind) {
    case 'SYSTEM':
      return profile.name;
    case 'CONTROL': {
      const method = column.gradingMethod;
      const didAttempt = profile.passRate >= 0.5 || (profile.avgScore > 0 && profile.present);
      if (method === 'PASS_FAIL') {
        return profile.passRate >= 0.5 ? 'зач' : 'нзч';
      }
      if (method === 'FIVE_POINT') {
        if (!didAttempt) return '';
        if (profile.avgScore >= 0.9) return 5;
        if (profile.avgScore >= 0.75) return 4;
        if (profile.avgScore >= 0.55) return 3;
        return 2;
      }
      if (method === 'PERCENTAGE') {
        return Math.round(profile.avgScore * 100);
      }
      if (method === 'HUNDRED_POINT') {
        return Math.round(profile.avgScore * 100);
      }
      const max = Number(column.config?.maxScore) || 20;
      if (!didAttempt) return 0;
      return Math.round(profile.avgScore * max);
    }
    case 'LESSON': {
      if (!profile.present) return '';
      return profile.passRate >= 0.5 ? '✓' : '';
    }
    case 'EXTRA_FIELD': {
      const defaultVal = column.config?.defaultValue;
      if (defaultVal != null && defaultVal !== '') return defaultVal;
      const dataType = column.config?.dataType;
      switch (dataType) {
        case 'INTEGER':
          return Math.round(profile.avgScore * 100);
        case 'DOUBLE':
          return Math.round(profile.avgScore * 1000) / 10;
        case 'BOOLEAN':
          return profile.present ? 'Да' : 'Нет';
        case 'DATE':
          return '2025-01-15';
        case 'DATETIME':
          return '2025-01-15 10:00';
        case 'URL':
          return 'https://example.com';
        case 'ENUM':
          return profile.label;
        default:
          return '—';
      }
    }
    case 'INDICATOR':
      return null;
    default:
      return '';
  }
}

const FORMAT_SCOPE_DATA = new Set(['ALL', 'DATA', 'DATA_CELLS']);
const FORMAT_SCOPE_HEADER = new Set(['ALL', 'HEADER']);
const FORMAT_SCOPE_SUMMARY = new Set(['ALL', 'SUMMARY']);

function matchFormatScope(ruleScope, targetScope) {
  const scope = ruleScope || 'ALL';
  if (targetScope === 'HEADER') return FORMAT_SCOPE_HEADER.has(scope);
  if (targetScope === 'SUMMARY') return FORMAT_SCOPE_SUMMARY.has(scope);
  return FORMAT_SCOPE_DATA.has(scope);
}

function applyFormatStyle(fmt, style) {
  if (!fmt) return;
  if (fmt.backgroundColor) style.backgroundColor = fmt.backgroundColor;
  if (fmt.textColor) style.color = fmt.textColor;
  if (fmt.bold) style.fontWeight = 700;
  if (fmt.italic) style.fontStyle = 'italic';
  if (fmt.wrapText) {
    style.whiteSpace = 'normal';
    style.wordBreak = 'break-word';
  }
  const hMap = { LEFT: 'left', CENTER: 'center', RIGHT: 'right' };
  const vMap = { TOP: 'top', MIDDLE: 'middle', BOTTOM: 'bottom' };
  if (fmt.horizontalAlign && hMap[fmt.horizontalAlign]) style.textAlign = hMap[fmt.horizontalAlign];
  if (fmt.verticalAlign && vMap[fmt.verticalAlign]) style.verticalAlign = vMap[fmt.verticalAlign];
}

function applyConditionalStyle(rule, style) {
  if (!rule) return;
  if (rule.backgroundColor) style.backgroundColor = rule.backgroundColor;
  if (rule.textColor) style.color = rule.textColor;
  if (rule.bold) style.fontWeight = 700;
  if (rule.italic) style.fontStyle = 'italic';
  if (rule.strikethrough) {
    style.textDecoration = (style.textDecoration ? style.textDecoration + ' ' : '') + 'line-through';
  }
}

function evaluateCondition(rule, value) {
  if (!rule) return false;
  const raw = value;
  const isEmpty = raw == null || raw === '' || (typeof raw === 'string' && raw.trim() === '');
  const type = rule.conditionType;
  if (type === 'IS_EMPTY') return isEmpty;
  if (type === 'IS_NOT_EMPTY') return !isEmpty;
  if (type === 'TEXT_CONTAINS' || type === 'CONTAINS') {
    const needle = String(rule.conditionValue ?? '').toLowerCase();
    if (!needle) return false;
    return String(raw ?? '').toLowerCase().includes(needle);
  }
  if (type === 'EQUAL' || type === 'EQUALS') {
    return String(raw ?? '') === String(rule.conditionValue ?? '');
  }
  if (type === 'NOT_EQUAL' || type === 'NOT_EQUALS') {
    return String(raw ?? '') !== String(rule.conditionValue ?? '');
  }
  if (type === 'BETWEEN') {
    const n = Number(raw);
    const [a, b] = String(rule.conditionValue ?? '').split(/[,;|..]+/).map((x) => Number(x.trim()));
    if (!Number.isFinite(n) || !Number.isFinite(a) || !Number.isFinite(b)) return false;
    const [lo, hi] = a <= b ? [a, b] : [b, a];
    return n >= lo && n <= hi;
  }
  const n = Number(raw);
  const target = Number(rule.conditionValue);
  if (!Number.isFinite(n) || !Number.isFinite(target)) return false;
  switch (type) {
    case 'LESS_THAN': return n < target;
    case 'LESS_OR_EQUAL': return n <= target;
    case 'GREATER_THAN': return n > target;
    case 'GREATER_OR_EQUAL': return n >= target;
    default: return false;
  }
}

function formatByGradingMethod(value, column, indicatorResult) {
  if (column?.kind === 'INDICATOR' && indicatorResult) {
    if (indicatorResult.display != null) return indicatorResult.display;
    if (indicatorResult.value == null) return '—';
    return String(indicatorResult.value);
  }
  if (value == null || value === '') return '';
  const method = column?.gradingMethod;
  if (method === 'PERCENTAGE') {
    const n = Number(value);
    if (!Number.isFinite(n)) return String(value);
    return `${n}%`;
  }
  if (method === 'PASS_FAIL') {
    const v = String(value).trim().toLowerCase();
    if (['зач', 'pass', 'да', 'true', '1'].includes(v)) return 'зач';
    if (['нзч', 'fail', 'нет', 'false', '0'].includes(v)) return 'нзч';
    return String(value);
  }
  return value;
}

export function autoColorize(indicatorResult, config, opts = {}) {
  if (!config || !indicatorResult) return null;
  const { indicatorType, aggregationType } = config;

  const GREEN  = { background: '#e6f7e6', text: '#1e6e1e' };
  const LIME   = { background: '#edfaea', text: '#3a7d1f' };
  const YELLOW = { background: '#fff9db', text: '#8a6d00' };
  const ORANGE = { background: '#fff3e0', text: '#a95f00' };
  const RED    = { background: '#fdeaea', text: '#c22929' };
  const GREY   = { background: '#f0f0f0', text: '#757575' };

  const v = indicatorResult.value;
  switch (indicatorType) {
    case 'TOTAL_SCORE':
    case 'AVERAGE_SCORE': {
      if (v == null) return GREY;
      if (opts.gradingMethod === 'FIVE_POINT') {
        const n = Number(v);
        if (n === 5) return GREEN;
        if (n === 4) return LIME;
        if (n === 3) return ORANGE;
        if (n === 2) return RED;
        return GREY;
      }
      const max = Number(opts.maxScale) || 100;
      const ratio = max > 0 ? v / max : 0;
      if (ratio >= 0.75) return GREEN;
      if (ratio >= 0.55) return YELLOW;
      if (ratio >= 0.35) return ORANGE;
      return RED;
    }
    case 'ADMISSION': {
      if (v === 1) return GREEN;
      const threshold = indicatorResult.threshold ?? Number(config.threshold);
      const fact = indicatorResult.factValue;
      if (Number.isFinite(threshold) && fact != null && fact >= threshold * 0.9 && fact < threshold) {
        return ORANGE;
      }
      return RED;
    }
    case 'SEMESTER_GRADE': {
      if (aggregationType === 'CUSTOM') return GREY;
      const n = Number(v);
      if (n === 5) return GREEN;
      if (n === 4) return LIME;
      if (n === 3) return ORANGE;
      if (n === 2) return RED;
      return GREY;
    }
    case 'ATTENDANCE_RATE': {
      if (v == null) return GREY;
      if (v >= 90) return GREEN;
      if (v >= 75) return LIME;
      if (v >= 50) return YELLOW;
      if (v >= 25) return ORANGE;
      return RED;
    }
    case 'CUSTOM':
      return GREY;
    default:
      return null;
  }
}

export function resolveCellAppearance({
  column,
  value,
  sheet,
  scope = 'DATA',
  indicatorResult = null,
  autoColorizeOpts = {},
  validation = null,
}) {
  const warnings = [];
  const style = {};
  const rowStyle = {};
  const classNames = [];
  const rowClassNames = [];
  let badge = null;

  const rawValue = indicatorResult ? indicatorResult.value : value;
  let displayValue = formatByGradingMethod(value, column, indicatorResult);

  if (scope === 'DATA' && Array.isArray(sheet?.validations)) {
    const validation = sheet.validations.find((v) => String(v.columnId) === String(column.id));
    if (validation && rawValue != null && rawValue !== '') {
      const n = Number(rawValue);
      if (Number.isFinite(n)) {
        const min = validation.minValue != null ? Number(validation.minValue) : null;
        const max = validation.maxValue != null ? Number(validation.maxValue) : null;
        if ((min != null && n < min) || (max != null && n > max)) {
          classNames.push('cell-invalid');
          badge = '⚠';
          warnings.push(
            validation.errorMessage ||
              `Значение ${n} вне диапазона [${min ?? '−∞'}..${max ?? '+∞'}]`,
          );
        }
      }
    }
  }

  if (Array.isArray(sheet?.formatting)) {
    sheet.formatting
      .filter((fmt) => String(fmt.columnId) === String(column.id))
      .filter((fmt) => matchFormatScope(fmt.scope, scope))
      .forEach((fmt) => applyFormatStyle(fmt, style));
  }

  let chipOption = null;
  if (scope === 'DATA'
      && (validation?.inputType === 'DROPDOWN' || validation?.inputType === 'MULTI_SELECT')
      && rawValue != null && rawValue !== '') {
    const opts = validation.options || [];
    chipOption = opts.find((o) => String(o.value) === String(rawValue)) || null;
    if (chipOption?.color)     style.backgroundColor = chipOption.color;
    if (chipOption?.textColor) style.color           = chipOption.textColor;
  }
  if (chipOption && (chipOption.label || chipOption.value)) {
    displayValue = chipOption.label || chipOption.value;
  }

  let matchedRulesCount = 0;
  if (scope === 'DATA' && Array.isArray(sheet?.conditional)) {
    const rules = sheet.conditional
      .filter((r) => String(r.columnId) === String(column.id))
      .slice()
      .sort((a, b) => (a.priority ?? 0) - (b.priority ?? 0));
    rules.forEach((rule) => {
      if (!evaluateCondition(rule, rawValue)) return;
      matchedRulesCount += 1;
      const applyTo = rule.applyTo || 'CELL';
      if (applyTo === 'ROW') {
        applyConditionalStyle(rule, rowStyle);
        rowClassNames.push('row-highlighted');
      } else {
        applyConditionalStyle(rule, style);
      }
    });
  }

  if (scope === 'DATA' && column.kind === 'INDICATOR' && indicatorResult) {
    const colorMode = column.config?.colorMode ?? 'AUTO';
    if (colorMode === 'CUSTOM') {
      const thresholds = Array.isArray(column.config?.colorThresholds)
        ? column.config.colorThresholds : [];
      const numVal = indicatorResult.value != null ? Number(indicatorResult.value) : NaN;
      const match = Number.isFinite(numVal)
        ? thresholds.find((t) => numVal >= Number(t.from) && numVal <= Number(t.to))
        : null;
      if (match) {
        if (match.background) style.backgroundColor = match.background;
        if (match.text) style.color = match.text;
      }
    } else if (colorMode === 'AUTO') {
      if (matchedRulesCount === 0) {
        const auto = autoColorize(indicatorResult, column.config, autoColorizeOpts);
        if (auto) {
          if (auto.background && !style.backgroundColor) style.backgroundColor = auto.background;
          if (auto.text && !style.color) style.color = auto.text;
        }
      }
    }
  }

  if (indicatorResult?.warnings?.length) warnings.push(...indicatorResult.warnings);

  const chipIsolated = chipOption != null && matchedRulesCount === 0;

  return {
    displayValue,
    style,
    className: classNames.join(' '),
    badge,
    warnings,
    rowStyle,
    rowClassName: rowClassNames.join(' '),
    chipOption,
    chipIsolated,
  };
}

export function topologicallySortIndicators(indicators) {
  const byId = new Map(indicators.map((c) => [Number(c.id), c]));
  const result = [];
  const visited = new Set();
  const visiting = new Set();

  function visit(col) {
    const id = Number(col.id);
    if (visited.has(id)) return;
    if (visiting.has(id)) return;
    visiting.add(id);
    const dep = col.config?.sourceIndicatorId;
    if (dep != null && byId.has(Number(dep))) {
      visit(byId.get(Number(dep)));
    }
    visiting.delete(id);
    visited.add(id);
    result.push(col);
  }

  indicators.forEach(visit);
  return result;
}

export function defaultColumnConfig(kind) {
  switch (kind) {
    case 'CONTROL':
      return {
        title: 'Новый контроль',
        kind: 'CONTROL',
        editable: true,
        width: 110,
        gradingMethod: 'POINTS',
        config: {
          controlType: 'LAB',
          maxScore: 20,
          minScore: 10,
          required: true,
          weight: 0,
        },
      };
    case 'LESSON':
      return {
        title: 'Новое занятие',
        kind: 'LESSON',
        editable: true,
        width: 100,
        gradingMethod: null,
        config: {
          date: new Date().toISOString().slice(0, 10),
          topic: '',
          lessonType: 'LECTURE',
          format: 'IN_PERSON',
        },
      };
    case 'INDICATOR':
      return {
        title: 'Итоговый показатель',
        kind: 'INDICATOR',
        editable: false,
        width: 110,
        gradingMethod: INDICATOR_MATRIX.TOTAL_SCORE.defaultGradingMethod,
        config: buildDefaultIndicatorConfig('TOTAL_SCORE'),
      };
    case 'EXTRA_FIELD':
      return {
        title: 'Доп. поле',
        kind: 'EXTRA_FIELD',
        editable: true,
        width: 120,
        gradingMethod: null,
        config: {
          dataType: 'STRING',
          defaultValue: '',
        },
      };
    default:
      return {
        title: 'Столбец',
        kind: 'SYSTEM',
        editable: false,
        width: 140,
        config: {},
      };
  }
}

export function defaultCellRule(ruleKind, columnId) {
  switch (ruleKind) {
    case 'validations':
      return {
        columnId,
        inputType: 'NUMBER',
        editable: true,
        required: true,
        minValue: 0,
        maxValue: 100,
        defaultValue: null,
        errorMessage: '',
        options: null,
      };
    case 'formulas':
      return {
        title: 'Новая формула',
        targetColumnId: columnId,
        expression: 'SUM(CONTROL)',
        dependencyColumnIds: [],
      };
    case 'formatting':
      return {
        columnId,
        scope: 'ALL',
        horizontalAlign: 'CENTER',
        verticalAlign: 'MIDDLE',
        bold: false,
        italic: false,
        wrapText: false,
        backgroundColor: null,
        textColor: null,
      };
    case 'conditional':
      return {
        columnId,
        applyTo: 'CELL',
        conditionType: 'LESS_THAN',
        conditionValue: '10',
        backgroundColor: '#fdeaea',
        textColor: '#c22929',
        bold: false,
        italic: false,
        strikethrough: false,
        priority: 1,
      };
    default:
      return {};
  }
}

export function addColumnToSheet(sheet, column) {
  const id = column.id ?? nextId(sheet.columns);
  return {
    ...sheet,
    columns: [...sheet.columns, { ...column, id }],
  };
}

export function addRuleToSheet(sheet, ruleKind, rule) {
  const collection = sheet[ruleKind] || [];
  return {
    ...sheet,
    [ruleKind]: [...collection, { ...rule, id: nextId(collection) }],
  };
}

export function removeFromSheet(sheet, ruleKind, ruleId) {
  return {
    ...sheet,
    [ruleKind]: (sheet[ruleKind] || []).filter((r) => r.id !== ruleId),
  };
}

export function updateInSheet(sheet, ruleKind, ruleId, patch) {
  return {
    ...sheet,
    [ruleKind]: (sheet[ruleKind] || []).map((r) => (r.id === ruleId ? { ...r, ...patch } : r)),
  };
}

export function moveColumn(sheet, columnId, direction) {
  const columns = [...sheet.columns].sort((a, b) => (a.order ?? a.id) - (b.order ?? b.id));
  const idx = columns.findIndex(c => c.id === columnId);
  
  if (idx < 0) return sheet;
  if (direction === 'up' && idx <= 1) return sheet;
  if (direction === 'down' && idx === columns.length - 1) return sheet;
  if (columns[idx].kind === 'SYSTEM') return sheet;

  const targetIdx = direction === 'up' ? idx - 1 : idx + 1;
  const temp = columns[idx];
  columns[idx] = columns[targetIdx];
  columns[targetIdx] = temp;

  return {
    ...sheet,
    columns: columns.map((col, index) => ({
      ...col,
      order: index + 1
    }))
  };
}

export function isRuleOrphan(rule, ruleKind, sheet) {
  const refId = ruleKind === 'formulas' ? rule.targetColumnId : rule.columnId;
  if (refId == null) return true;
  return !sheet.columns.some((c) => String(c.id) === String(refId));
}

export function newEmptySheet(title) {
  return {
    title,
    columns: [
      { id: 1, title: 'Студент', kind: 'SYSTEM', editable: false, width: 220, order: 1, config: { source: 'student.name' } },
    ],
    groups: [],
    formulas: [],
    validations: [],
    formatting: [],
    conditional: [],
  };
}

const ATTEMPT_HARD_CAP = 20;
const NUMERIC_AGG_REQUIRING_KINDS = new Set(['BEST', 'AVG']);

export function validateAttemptLog(columns) {
  const errors = [];
  if (!Array.isArray(columns)) return errors;

  const attemptCols = columns.filter((c) => c.config?.attemptLog?.enabled);
  if (attemptCols.length === 0) return errors;

  attemptCols.forEach((col) => {
    const al = col.config.attemptLog;
    const max = Number(al.maxAttempts);
    if (!max || max < 1) {
      errors.push({ field: `col-${col.id}.attemptLog.maxAttempts`, message: `«${col.title}»: Макс. итераций должно быть ≥ 1` });
    } else if (max > ATTEMPT_HARD_CAP) {
      errors.push({ field: `col-${col.id}.attemptLog.maxAttempts`, message: `«${col.title}»: Макс. итераций не может превышать ${ATTEMPT_HARD_CAP}` });
    }
  });

  attemptCols.forEach((col) => {
    const al = col.config.attemptLog;
    if (NUMERIC_AGG_REQUIRING_KINDS.has(al.aggregation)) {
      const isNumeric = isNumericGrading(col)
        || ['INTEGER', 'DOUBLE', 'PERCENTAGE'].includes(col.config?.dataType);
      if (!isNumeric) {
        errors.push({
          field: `col-${col.id}.attemptLog.aggregation`,
          message: `«${col.title}»: Агрегация «${al.aggregation}» доступна только для числовых колонок`,
        });
      }
    }
  });

  return errors;
}
