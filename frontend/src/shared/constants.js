export const AUTH_BASE_URL = import.meta.env.VITE_AUTH_URL || 'http://localhost:8082/api/auth';
export const CORE_BASE_URL = import.meta.env.VITE_CORE_API_URL || 'http://localhost:8090/api';

export const SESSION_KEY = 'teacher-statement-ui.session.v1';

export const enumLabels = {
  role: { ADMIN: 'Администратор', TEACHER: 'Преподаватель', STUDENT: 'Студент' },
  status: {
    ACTIVE: 'Активно',
    ARCHIVED: 'В архиве',
    DRAFT: 'Черновик',
    PUBLISHED: 'Опубликовано',
    COMPILED: 'Собрано',
    EXPORTED: 'Экспортировано',
    SYNCED: 'Синхронизировано',
    FAILED: 'Ошибка',
    CREATED: 'Создано',
    QUEUED: 'В очереди',
    RUNNING: 'Выполняется',
    SUCCEEDED: 'Готово',
  },
  semester: { AUTUMN: 'Осенний семестр', SPRING: 'Весенний семестр' },
  examType: { EXAM: 'Экзамен', PASS: 'Зачёт', SCORE: 'Дифф. зачёт' },
  generationMode: { PREVIEW: 'Предпросмотр', EXPORT: 'Экспорт' },
  columnKind: { CONTROL: 'Вид контроля', LESSON: 'Занятие', INDICATOR: 'Итоговый показатель', EXTRA_FIELD: 'Доп. поле', SYSTEM: 'Системное' },
  rowKind: { STUDENT: 'Студент', SUMMARY: 'Итог', TECHNICAL: 'Техническая' },
  dataType: { STRING: 'Строка', INTEGER: 'Целое', DOUBLE: 'Число', BOOLEAN: 'Да/нет', DATE: 'Дата', DATETIME: 'Дата и время', ENUM: 'Список', TEXT: 'Текст', URL: 'Ссылка' },
  gradingMethod: { POINTS: 'Баллы', PASS_FAIL: 'Зачёт/незачёт', FIVE_POINT: '5-балльная', HUNDRED_POINT: '100-балльная', PERCENTAGE: 'Проценты', LETTER: 'Буквенная' },
  controlType: { LECTURE: 'Лекция', LAB: 'Лабораторная', PRACTICE: 'Практика', TEST: 'Контрольная', HOMEWORK: 'Домашнее задание', COURSEWORK: 'Курсовая работа', ESSAY: 'Реферат', PROJECT: 'Проект', EXAM: 'Экзамен', PASS: 'Зачёт', SCORE: 'Дифф. зачёт' },
  lessonType: { LECTURE: 'Лекция', LAB: 'Лабораторная', PRACTICE: 'Практика', SEMINAR: 'Семинар', CONSULTATION: 'Консультация', EXAM_SESSION: 'Сессия' },
  lessonFormat: { IN_PERSON: 'Очно', ONLINE: 'Онлайн', HYBRID: 'Гибрид' },
  indicatorType: { TOTAL_SCORE: 'Суммарный балл', AVERAGE_SCORE: 'Средний балл', ADMISSION: 'Допуск', SEMESTER_GRADE: 'Оценка за семестр', ATTENDANCE_RATE: 'Посещаемость', CUSTOM: 'Пользовательский' },
  aggregationType: {
    SUM: 'Сумма',
    AVERAGE: 'Среднее',
    WEIGHTED_AVERAGE: 'Средневзвешенное',
    MIN: 'Минимум',
    MAX: 'Максимум',
    COUNT: 'Количество',
    COUNT_IF: 'По условию',
    PERCENTAGE: 'Процент',
    ALL_REQUIRED_PASSED: 'Все обязательные сданы',
    MIN_COUNT: 'Минимум сданных',
    MIN_TOTAL_SCORE: 'Минимальная сумма баллов',
    MIN_ATTENDANCE: 'Минимальный % посещаемости',
    SCALE_MAPPING: 'По шкале диапазонов',
    CUSTOM: 'Формула',
  },
  admissionRule: {
    ALL_REQUIRED_PASSED: 'Все обязательные сданы',
    MIN_COUNT: 'Количество сданных ≥ порога',
    MIN_TOTAL_SCORE: 'Сумма баллов ≥ порога',
    MIN_ATTENDANCE: '% посещаемости ≥ порога',
  },
  inputType: { TEXT: 'Текст', NUMBER: 'Число', DROPDOWN: 'Список', CHECKBOX: 'Флажок', DATE_PICKER: 'Дата', MULTI_SELECT: 'Мультивыбор' },
  formulaScope: { COLUMN: 'Колонка', CELL: 'Ячейка', INDICATOR: 'Показатель' },
  formatScope: { HEADER: 'Только шапка', DATA: 'Только данные', ALL: 'Шапка и данные' },
  applyScope: { CELL: 'Ячейка', ROW: 'Вся строка' },
  roundingMode: { NONE: 'Без округления', ROUND: 'Математическое', FLOOR: 'Вниз', CEILING: 'Вверх' },
  horizontalAlign: { LEFT: 'Слева', CENTER: 'По центру', RIGHT: 'Справа' },
  verticalAlign: { TOP: 'Сверху', MIDDLE: 'По центру', BOTTOM: 'Снизу' },
  conditionType: {
    LESS_THAN: 'Меньше',
    LESS_OR_EQUAL: 'Меньше или равно',
    GREATER_THAN: 'Больше',
    GREATER_OR_EQUAL: 'Больше или равно',
    EQUAL: 'Равно',
    NOT_EQUAL: 'Не равно',
    BETWEEN: 'В диапазоне',
    IS_EMPTY: 'Пусто',
    IS_NOT_EMPTY: 'Не пусто',
    TEXT_CONTAINS: 'Содержит',
    CUSTOM_FORMULA: 'Формула',
  },
  providerType: { GOOGLE_SHEETS: 'Google Sheets' },
  attemptAggregation: {
    LAST_FILLED:  'Последняя непустая',
    FIRST_FILLED: 'Первая непустая',
    BEST:         'Лучший результат (max)',
    AVG:          'Среднее',
  },
};

export const options = {
  semesters: ['AUTUMN', 'SPRING'],
  examTypes: ['EXAM', 'PASS', 'SCORE'],
  columnKinds: ['CONTROL', 'LESSON', 'INDICATOR', 'EXTRA_FIELD', 'SYSTEM'],
  dataTypes: ['STRING', 'INTEGER', 'DOUBLE', 'BOOLEAN', 'DATE', 'DATETIME', 'ENUM', 'TEXT', 'URL'],
  gradingMethods: ['POINTS', 'PASS_FAIL', 'FIVE_POINT', 'HUNDRED_POINT', 'PERCENTAGE', 'LETTER'],
  controlTypes: ['LECTURE', 'LAB', 'PRACTICE', 'TEST', 'HOMEWORK', 'COURSEWORK', 'ESSAY', 'PROJECT', 'EXAM', 'PASS', 'SCORE'],
  lessonTypes: ['LECTURE', 'LAB', 'PRACTICE', 'SEMINAR', 'CONSULTATION', 'EXAM_SESSION'],
  lessonFormats: ['IN_PERSON', 'ONLINE', 'HYBRID'],
  indicatorTypes: ['TOTAL_SCORE', 'AVERAGE_SCORE', 'ADMISSION', 'SEMESTER_GRADE', 'ATTENDANCE_RATE', 'CUSTOM'],
  aggregationTypes: [
    'SUM', 'AVERAGE', 'WEIGHTED_AVERAGE', 'MIN', 'MAX', 'COUNT', 'COUNT_IF', 'PERCENTAGE',
    'ALL_REQUIRED_PASSED', 'MIN_COUNT', 'MIN_TOTAL_SCORE', 'MIN_ATTENDANCE',
    'SCALE_MAPPING',
    'CUSTOM',
  ],
  admissionRules: ['ALL_REQUIRED_PASSED', 'MIN_COUNT', 'MIN_TOTAL_SCORE', 'MIN_ATTENDANCE'],
  inputTypes: ['TEXT', 'NUMBER', 'DROPDOWN', 'CHECKBOX', 'DATE_PICKER', 'MULTI_SELECT'],
  generationModes: ['PREVIEW', 'EXPORT'],
  formulaScopes: ['COLUMN', 'CELL', 'INDICATOR'],
  formatScopes: ['HEADER', 'DATA', 'ALL'],
  applyScopes: ['CELL', 'ROW'],
  roundingModes: ['NONE', 'ROUND', 'FLOOR', 'CEILING'],
  horizontalAligns: ['LEFT', 'CENTER', 'RIGHT'],
  verticalAligns: ['TOP', 'MIDDLE', 'BOTTOM'],
  conditionTypes: ['LESS_THAN', 'LESS_OR_EQUAL', 'GREATER_THAN', 'GREATER_OR_EQUAL', 'EQUAL', 'NOT_EQUAL', 'BETWEEN', 'IS_EMPTY', 'IS_NOT_EMPTY', 'TEXT_CONTAINS', 'CUSTOM_FORMULA'],
  providers: ['GOOGLE_SHEETS'],
};

export const FINAL_CONTROL_TYPES = ['EXAM', 'PASS', 'SCORE'];

export const CONTROL_TYPE_TO_GRADING_METHOD = {
  EXAM: 'FIVE_POINT',
  SCORE: 'FIVE_POINT',
  PASS: 'PASS_FAIL',
};

export const GRADING_METHOD_HINT = {
  FIVE_POINT: '2 … 5',
  PASS_FAIL: 'Зачтено / Не зачтено',
};

export const NON_GRADED_CONTROL_TYPES = ['LECTURE'];

export function isGradedControlType(controlType) {
  if (!controlType) return false;
  if (FINAL_CONTROL_TYPES.includes(controlType)) return false;
  if (NON_GRADED_CONTROL_TYPES.includes(controlType)) return false;
  return options.controlTypes.includes(controlType);
}

export const GRADED_GRADING_METHODS = ['POINTS', 'HUNDRED_POINT', 'FIVE_POINT', 'PERCENTAGE', 'PASS_FAIL'];

export const metaDictionary = {
  domains: {
    GEN: {
      label: 'Общая информация',
      description: 'Дисциплина, семестр, учебный год, форма аттестации и листы шаблона — относятся ко всей ведомости.',
      kind: 'gen',
      color: 'var(--gen-500)',
      bg: 'var(--gen-50)',
      icon: 'book',
    },
    RAW: {
      label: 'Строки',
      description: 'Повторяющиеся элементы — конкретные студенты и группы. Преподаватель не редактирует структуру строк.',
      kind: 'raw',
      color: 'var(--raw-500)',
      bg: 'var(--raw-50)',
      icon: 'users',
    },
    COL: {
      label: 'Столбцы',
      description: 'Виды контроля, занятия, группировки и итоговые показатели. Недоступны для редактирования преподавателям.',
      kind: 'col',
      color: 'var(--col-500)',
      bg: 'var(--col-50)',
      icon: 'columns',
    },
    CELL: {
      label: 'Ячейки',
      description: 'Формулы, валидация, форматирование и условное форматирование — определяют поведение ввода и отображения.',
      kind: 'cell',
      color: 'var(--cell-500)',
      bg: 'var(--cell-50)',
      icon: 'paint',
    },
  },

  columnKinds: {
    CONTROL: { icon: 'controlKind', tone: 'kind-control', color: 'var(--kind-control)' },
    LESSON: { icon: 'lessonKind', tone: 'kind-lesson', color: 'var(--kind-lesson)' },
    INDICATOR: { icon: 'indicatorKind', tone: 'kind-indicator', color: 'var(--kind-indicator)' },
    EXTRA_FIELD: { icon: 'extraKind', tone: 'kind-extra', color: 'var(--kind-extra)' },
    SYSTEM: { icon: 'systemKind', tone: 'kind-system', color: 'var(--kind-system)' },
  },

  cellRuleTypes: {
    validations: { icon: 'shield', label: 'Валидация данных', description: 'Тип ввода, обязательность, диапазон, варианты.' },
    formulas: { icon: 'function', label: 'Формулы', description: 'Вычисление значения ячейки на основе зависимостей.' },
    formatting: { icon: 'palette', label: 'Форматирование', description: 'Шрифт, цвет, выравнивание и поведение текста.' },
    conditional: { icon: 'bolt', label: 'Условное форматирование', description: 'Выделение ячеек/строк по условию.' },
  },

  indicatorPresets: {
    TOTAL_SCORE: {
      icon: 'sigma',
      label: 'Суммарный балл',
      shortDescription: 'Сумма или средневзвешенная по баллам контролей',
      resultFormat: 'число',
    },
    AVERAGE_SCORE: {
      icon: 'sigma',
      label: 'Средний балл',
      shortDescription: 'Среднее арифметическое или взвешенное по баллам контролей',
      resultFormat: 'число',
    },
    ADMISSION: {
      icon: 'shield',
      label: 'Допуск',
      shortDescription: 'Булев результат: студент допущен к экзамену, если выполнено условие',
      resultFormat: 'да / нет',
    },
    SEMESTER_GRADE: {
      icon: 'graduationCap',
      label: 'Оценка за семестр',
      shortDescription: 'Отображение числового итога в 5-балльную шкалу или в букву',
      resultFormat: '5-балльная',
    },
    ATTENDANCE_RATE: {
      icon: 'calendar',
      label: 'Посещаемость',
      shortDescription: 'Процент посещённых занятий от общего числа',
      resultFormat: 'процент',
    },
    CUSTOM: {
      icon: 'function',
      label: 'Своё выражение',
      shortDescription: 'Произвольная формула с зависимостями',
      resultFormat: 'свободный',
    },
  },

  providers: {
    GOOGLE_SHEETS: { icon: 'spreadsheet', tone: 'success' },
  },
};

export function label(value, group = 'status') {
  return enumLabels[group]?.[value] || value || '—';
}

export function statusTone(value) {
  if (['ACTIVE', 'PUBLISHED', 'EXPORTED', 'SYNCED', 'SUCCEEDED'].includes(value)) return 'success';
  if (['FAILED'].includes(value)) return 'danger';
  if (['DRAFT', 'CREATED', 'QUEUED'].includes(value)) return 'warning';
  if (['RUNNING', 'COMPILED'].includes(value)) return 'primary';
  return 'muted';
}

export function formatDate(value, options = { dateStyle: 'medium', timeStyle: 'short' }) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return new Intl.DateTimeFormat('ru-RU', options).format(date);
}

export function formatDateOnly(value) {
  return formatDate(value, { day: 'numeric', month: 'short', year: 'numeric' });
}

export function formatShortDate(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return new Intl.DateTimeFormat('ru-RU', { day: '2-digit', month: '2-digit' }).format(date);
}

export function fullName(user) {
  if (!user) return 'Преподаватель';
  return [user.firstName, user.lastName].filter(Boolean).join(' ') || user.email || 'Преподаватель';
}

export function cellDisplay(cell) {
  if (!cell) return '';
  if (cell.computedDisplay) return cell.computedDisplay;
  if (cell.valueText) return cell.valueText;
  if (cell.valueNumber !== null && cell.valueNumber !== undefined) return cell.valueNumber;
  if (cell.valueBoolean !== null && cell.valueBoolean !== undefined) return cell.valueBoolean ? 'Да' : 'Нет';
  if (cell.valueDate) return cell.valueDate;
  if (cell.valueDatetime) return formatDate(cell.valueDatetime);
  if (cell.valueJson) return typeof cell.valueJson === 'string' ? cell.valueJson : JSON.stringify(cell.valueJson);
  return '';
}

export function byId(items = []) {
  return Object.fromEntries(items.map((item) => [item.id, item]));
}

export function relativeTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const now = Date.now();
  const diff = Math.round((now - date.getTime()) / 1000);
  if (diff < 60) return 'только что';
  if (diff < 3600) return `${Math.floor(diff / 60)} мин назад`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} ч назад`;
  if (diff < 86400 * 7) return `${Math.floor(diff / 86400)} дн. назад`;
  return formatDateOnly(value);
}

export function resolveActiveTerm(offerings = []) {
  if (offerings.length > 0) {
    const latest = [...offerings].sort(
      (a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0),
    )[0];
    if (latest?.semester && latest?.academicYear) {
      return { semester: latest.semester, academicYear: latest.academicYear };
    }
  }
  const now = new Date();
  const month = now.getMonth() + 1;
  if (month >= 8) {
    return { semester: 'AUTUMN', academicYear: now.getFullYear() };
  }
  return { semester: 'SPRING', academicYear: now.getFullYear() - 1 };
}

export function formatTerm({ semester, academicYear }) {
  const sem = label(semester, 'semester') || '';
  if (!academicYear) return sem;
  const yearStr = String(academicYear);
  if (yearStr.includes('/')) return `${sem} ${yearStr}`;
  const yearNum = Number(yearStr);
  if (Number.isNaN(yearNum)) return `${sem} ${yearStr}`;
  const next = String(yearNum + 1).slice(-2);
  return `${sem} ${yearNum}/${next}`;
}

export const CHIP_COLOR_PRESETS = [
  { key: 'success',  bg: '#E6F4EA', fg: '#137333', label: 'Зелёный' },
  { key: 'danger',   bg: '#FCE8E6', fg: '#C5221F', label: 'Красный' },
  { key: 'warning',  bg: '#FEF7E0', fg: '#EA8600', label: 'Жёлтый' },
  { key: 'info',     bg: '#E8F0FE', fg: '#1A73E8', label: 'Синий' },
  { key: 'neutral',  bg: '#F1F3F4', fg: '#3C4043', label: 'Серый' },
  { key: 'purple',   bg: '#F3E8FD', fg: '#8430CE', label: 'Фиолетовый' },
];
