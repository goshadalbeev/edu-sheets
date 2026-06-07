import React from 'react';

if (typeof document !== 'undefined') {
  const STYLE_ID = '_formula-rich-input-style';
  if (!document.getElementById(STYLE_ID)) {
    const style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent = `
      [data-formula-editor]:empty::before {
        content: attr(data-placeholder);
        color: var(--text-muted, #9ca3af);
        pointer-events: none;
      }
      [data-formula-editor]:focus:empty::before {
        content: attr(data-placeholder);
        color: var(--text-muted, #9ca3af);
      }
    `;
    document.head.appendChild(style);
  }
}

export const KNOWN_FUNCTIONS = new Set([
  'SUM', 'AVG', 'AVERAGE', 'MIN', 'MAX', 'COUNT', 'COUNTA', 'COUNTIF', 'COUNTIFS',
  'IF', 'IFS', 'IFERROR', 'IFNA',
  'AND', 'OR', 'NOT', 'TRUE', 'FALSE',
  'ROUND', 'ROUNDUP', 'ROUNDDOWN', 'FLOOR', 'CEILING',
  'ABS', 'INT', 'TRUNC', 'MOD', 'POWER', 'SQRT', 'SIGN',
  'CONCAT', 'CONCATENATE', 'TEXT', 'LEN', 'UPPER', 'LOWER', 'TRIM',
  'NOW', 'TODAY', 'YEAR', 'MONTH', 'DAY',
  'LOOKUP', 'VLOOKUP', 'HMATCH', 'MATCH', 'INDEX',
  'ISBLANK', 'ISNUMBER', 'ISTEXT', 'ISERROR',
]);

const FUNCTION_REFERENCE = [
  {
    category: 'Ссылки на колонки',
    items: [
      { sig: '@ название',   desc: 'Введите @ и начните писать название колонки — появится список.' },
      { sig: 'Чип «Вставить колонку»', desc: 'Нажмите кнопку с именем колонки снизу — вставится автоматически.' },
    ],
  },
  {
    category: 'Сумма и статистика',
    items: [
      { sig: 'SUM(a, b, …)',                          desc: 'Сумма аргументов.' },
      { sig: 'AVERAGE(a, b, …)',                       desc: 'Среднее арифметическое.' },
      { sig: 'MIN(a, b, …)',                           desc: 'Минимальное значение.' },
      { sig: 'MAX(a, b, …)',                           desc: 'Максимальное значение.' },
      { sig: 'COUNT(a, b, …)',                         desc: 'Количество числовых ячеек.' },
      { sig: 'COUNTA(a, b, …)',                        desc: 'Количество непустых ячеек.' },
      { sig: 'COUNTIF(диапазон, условие)',             desc: 'Количество ячеек, удовлетворяющих условию.' },
    ],
  },
  {
    category: 'Математические',
    items: [
      { sig: 'ROUND(число, знаки)',   desc: 'Округление до N знаков.' },
      { sig: 'ROUNDUP(число, знаки)', desc: 'Округление вверх.' },
      { sig: 'ROUNDDOWN(число, знаки)', desc: 'Округление вниз.' },
      { sig: 'FLOOR(число)',          desc: 'Наибольшее целое ≤ числа.' },
      { sig: 'CEILING(число)',        desc: 'Наименьшее целое ≥ числа.' },
      { sig: 'ABS(число)',            desc: 'Абсолютное значение (модуль).' },
      { sig: 'INT(число)',            desc: 'Целая часть числа (обрезает дробь).' },
      { sig: 'MOD(число, делитель)',  desc: 'Остаток от деления.' },
      { sig: 'POWER(основание, степень)', desc: 'Возведение в степень.' },
      { sig: 'SQRT(число)',           desc: 'Квадратный корень.' },
    ],
  },
  {
    category: 'Логические',
    items: [
      { sig: 'IF(условие, если_да, если_нет)',   desc: 'Условное выражение.' },
      { sig: 'IFS(усл1, знач1, усл2, знач2, …)', desc: 'Несколько условий подряд.' },
      { sig: 'IFERROR(выражение, если_ошибка)',  desc: 'Заменяет ошибку на значение.' },
      { sig: 'AND(a, b, …)',                      desc: 'Истина, если все аргументы истинны.' },
      { sig: 'OR(a, b, …)',                       desc: 'Истина, если хотя бы один аргумент истинен.' },
      { sig: 'NOT(условие)',                      desc: 'Отрицание логического значения.' },
    ],
  },
  {
    category: 'Текстовые',
    items: [
      { sig: 'CONCAT(a, b, …)',      desc: 'Склеить строки.' },
      { sig: 'TEXT(число, формат)',  desc: 'Число в строку по формату (напр. "0.0").' },
      { sig: 'LEN(строка)',          desc: 'Длина строки.' },
      { sig: 'UPPER(строка) / LOWER(строка)', desc: 'В верхний / нижний регистр.' },
      { sig: 'TRIM(строка)',         desc: 'Убрать лишние пробелы.' },
    ],
  },
  {
    category: 'Дата и время',
    items: [
      { sig: 'TODAY()',                                 desc: 'Текущая дата.' },
      { sig: 'YEAR(дата) / MONTH(дата) / DAY(дата)',   desc: 'Год / месяц / день из даты.' },
    ],
  },
  {
    category: 'Проверки',
    items: [
      { sig: 'ISBLANK(ячейка)', desc: 'Истина, если ячейка пустая.' },
      { sig: 'ISNUMBER(знач)',  desc: 'Истина, если значение — число.' },
      { sig: 'ISTEXT(знач)',    desc: 'Истина, если значение — текст.' },
      { sig: 'ISERROR(знач)',   desc: 'Истина, если значение — ошибка.' },
    ],
  },
];

export function extractIdRefs(expression) {
  if (!expression) return new Set();
  const refs = new Set();
  const re = /\{(\d+)\}/g;
  let m;
  while ((m = re.exec(expression)) !== null) refs.add(m[1]);
  return refs;
}

export function extractIdentifiers(expression) {
  if (!expression) return new Set();
  const cleaned = expression.replace(/"(?:[^"\\]|\\.)*"/g, '""');
  const identifiers = new Set();
  const re = /\b[A-Za-z_][A-Za-z0-9_]*\b/g;
  let m;
  while ((m = re.exec(cleaned)) !== null) identifiers.add(m[0]);
  return identifiers;
}

function makeChipElement(id, title) {
  const el = document.createElement('span');
  el.setAttribute('contenteditable', 'false');
  el.dataset.columnId = String(id);
  el.textContent = title;
  Object.assign(el.style, {
    display: 'inline',
    padding: '1px 6px 2px',
    background: 'var(--brand-50, #eff6ff)',
    color: 'var(--brand-700, #1d4ed8)',
    border: '1px solid var(--brand-200, #bfdbfe)',
    borderRadius: '4px',
    fontFamily: 'inherit',
    fontSize: 'inherit',
    lineHeight: 'inherit',
    cursor: 'default',
    userSelect: 'all',
    WebkitUserSelect: 'all',
    verticalAlign: 'baseline',
    whiteSpace: 'nowrap',
  });
  return el;
}

function serializeEditor(editorEl) {
  if (!editorEl) return '';
  let result = '';
  let firstBlock = true;

  function walkNode(node, isTopLevel) {
    if (node.nodeType === Node.TEXT_NODE) {
      result += node.textContent;
      return;
    }
    if (node.nodeType !== Node.ELEMENT_NODE) return;

    const id = node.dataset?.columnId;
    if (id) {
      result += `{${id}}`;
      return;
    }
    if (node.nodeName === 'BR') {
      result += '\n';
      return;
    }
    if (isTopLevel && node.nodeName === 'DIV') {
      if (!firstBlock) result += '\n';
      firstBlock = false;
      for (const child of node.childNodes) walkNode(child, false);
      return;
    }
    for (const child of node.childNodes) walkNode(child, false);
  }

  for (const child of editorEl.childNodes) walkNode(child, true);
  return result;
}

function buildEditorDOM(editorEl, expr, idToCol) {
  editorEl.innerHTML = '';
  if (!expr) return;

  const re = /\{(\d+)\}/g;
  let lastIndex = 0;
  let m;

  while ((m = re.exec(expr)) !== null) {
    if (m.index > lastIndex) {
      editorEl.appendChild(document.createTextNode(expr.slice(lastIndex, m.index)));
    }
    const id = m[1];
    const col = idToCol[id];
    editorEl.appendChild(makeChipElement(id, col ? col.title : `{${id}}`));
    lastIndex = m.index + m[0].length;
  }

  if (lastIndex < expr.length) {
    editorEl.appendChild(document.createTextNode(expr.slice(lastIndex)));
  }
}

const FormulaRichInput = React.forwardRef(function FormulaRichInput(
  { value, onRawChange, onFlush, columns, readOnly, hasError, placeholder },
  ref,
) {
  const editorRef = React.useRef(null);
  const isDirtyRef = React.useRef(false);
  const lastSyncedRef = React.useRef(value || '');

  const mentionAnchorRef = React.useRef(null);

  const [suggest, setSuggest] = React.useState({
    open: false,
    type: null,
    items: [],
    idx: 0,
    query: '',
    word: '',
  });

  const idToCol = React.useMemo(() => {
    const m = {};
    (columns || []).forEach((c) => { m[String(c.id)] = c; });
    return m;
  }, [columns]);

  const pickableCols = React.useMemo(
    () => (columns || []).filter((c) => c.kind !== 'SYSTEM'),
    [columns],
  );

  const [editorEmpty, setEditorEmpty] = React.useState(!(value || '').trim());

  React.useLayoutEffect(() => {
    const el = editorRef.current;
    if (!el) return;
    buildEditorDOM(el, value || '', idToCol);
    lastSyncedRef.current = value || '';
    setEditorEmpty(!(value || '').trim());
  }, []);

  React.useLayoutEffect(() => {
    const incoming = value || '';
    if (isDirtyRef.current) return;
    if (incoming === lastSyncedRef.current) return;
    lastSyncedRef.current = incoming;
    const el = editorRef.current;
    if (el) {
      buildEditorDOM(el, incoming, idToCol);
      setEditorEmpty(!incoming.trim());
    }
  }, [value, idToCol]);

  React.useImperativeHandle(ref, () => ({
    insertChip(col) {
      if (readOnly) return;
      const el = editorRef.current;
      if (!el) return;
      el.focus();

      const chip = makeChipElement(String(col.id), col.title);
      const sel = window.getSelection();
      if (sel && sel.rangeCount > 0) {
        const range = sel.getRangeAt(0);
        range.deleteContents();
        range.insertNode(chip);
        const after = document.createRange();
        after.setStartAfter(chip);
        after.collapse(true);
        sel.removeAllRanges();
        sel.addRange(after);
      } else {
        el.appendChild(chip);
      }

      const raw = serializeEditor(el);
      onRawChange(raw);
      setEditorEmpty(!raw.trim());
      isDirtyRef.current = false;
      lastSyncedRef.current = raw;
      onFlush(raw);
    },
    focus() { editorRef.current?.focus(); },
  }), [readOnly, onRawChange, onFlush]);

  function getTextBeforeCursor() {
    const sel = window.getSelection();
    if (!sel || !sel.rangeCount) return { text: '', node: null, offset: 0 };
    const range = sel.getRangeAt(0);
    if (range.startContainer.nodeType !== Node.TEXT_NODE) {
      return { text: '', node: null, offset: 0 };
    }
    return {
      text: range.startContainer.textContent.substring(0, range.startOffset),
      node: range.startContainer,
      offset: range.startOffset,
    };
  }

  function insertColumnFromMention(col) {
    const anchor = mentionAnchorRef.current;
    if (!anchor) return;

    const sel = window.getSelection();
    if (!sel) return;

    if (anchor.node && anchor.node.nodeType === Node.TEXT_NODE) {
      const curRange = sel.rangeCount > 0 ? sel.getRangeAt(0) : null;
      const curOffset = (curRange && curRange.startContainer === anchor.node)
        ? curRange.startOffset
        : anchor.node.textContent.length;

      const delRange = document.createRange();
      delRange.setStart(anchor.node, anchor.offset);
      delRange.setEnd(anchor.node, curOffset);
      delRange.deleteContents();
    }

    const chip = makeChipElement(String(col.id), col.title);
    const sel2 = window.getSelection();
    if (sel2 && sel2.rangeCount > 0) {
      const r = sel2.getRangeAt(0);
      r.insertNode(chip);
      const after = document.createRange();
      after.setStartAfter(chip);
      after.collapse(true);
      sel2.removeAllRanges();
      sel2.addRange(after);
    } else {
      editorRef.current?.appendChild(chip);
    }

    mentionAnchorRef.current = null;
    const raw = serializeEditor(editorRef.current);
    onRawChange(raw);
    setEditorEmpty(!raw.trim());
    setSuggest({ open: false, type: null, items: [], idx: 0, query: '', word: '' });
    isDirtyRef.current = false;
    lastSyncedRef.current = raw;
    onFlush(raw);
  }

  function insertFunctionCompletion(fnName) {
    const sel = window.getSelection();
    if (!sel || !sel.rangeCount) return;
    const range = sel.getRangeAt(0);
    if (range.startContainer.nodeType !== Node.TEXT_NODE) return;

    const word = suggest.word;
    const curOffset = range.startOffset;
    const wordStart = Math.max(0, curOffset - word.length);

    const textNode = range.startContainer;
    const delRange = document.createRange();
    delRange.setStart(textNode, wordStart);
    delRange.setEnd(textNode, curOffset);
    delRange.deleteContents();

    const toInsert = fnName + '(';
    const newNode = document.createTextNode(toInsert);
    delRange.insertNode(newNode);

    const after = document.createRange();
    after.setStart(newNode, toInsert.length);
    after.collapse(true);
    sel.removeAllRanges();
    sel.addRange(after);

    isDirtyRef.current = true;
    const raw = serializeEditor(editorRef.current);
    onRawChange(raw);
    setEditorEmpty(!raw.trim());
    setSuggest({ open: false, type: null, items: [], idx: 0, query: '', word: '' });
  }

  function handleInput() {
    isDirtyRef.current = true;
    const el = editorRef.current;
    if (!el) return;
    const raw = serializeEditor(el);
    onRawChange(raw);
    setEditorEmpty(!raw.trim());

    const { text, node, offset } = getTextBeforeCursor();

    const atMatch = text.match(/@([^@\s{}\(\),.;=+\-*/\\]*)$/);
    if (atMatch) {
      const query = atMatch[1];
      const atOffset = offset - 1 - query.length;
      if (atOffset >= 0) {
        mentionAnchorRef.current = { node, offset: atOffset };
        const filtered = pickableCols
          .filter((c) => c.title.toLowerCase().includes(query.toLowerCase()))
          .slice(0, 10);
        setSuggest({ open: filtered.length > 0, type: 'column', items: filtered, idx: 0, query, word: '' });
        return;
      }
    }

    const fnMatch = text.match(/([A-Z_][A-Z0-9_]*)$/);
    if (fnMatch && fnMatch[1].length >= 2) {
      const word = fnMatch[1];
      const fnItems = [...KNOWN_FUNCTIONS]
        .filter((f) => f.startsWith(word) && f !== word)
        .sort()
        .slice(0, 8);
      setSuggest({ open: fnItems.length > 0, type: 'function', items: fnItems, idx: 0, query: '', word });
      return;
    }

    setSuggest((s) => (s.open ? { ...s, open: false } : s));
  }

  function handleKeyDown(e) {
    if (e.key === 'Enter') {
      e.preventDefault();
      if (suggest.open && suggest.items.length > 0) {
        const item = suggest.items[suggest.idx];
        if (item) {
          if (suggest.type === 'column') insertColumnFromMention(item);
          else insertFunctionCompletion(item);
        }
        return;
      }
      editorRef.current?.blur();
      return;
    }

    if (suggest.open) {
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        setSuggest((s) => ({ ...s, idx: Math.min(s.idx + 1, s.items.length - 1) }));
        return;
      }
      if (e.key === 'ArrowUp') {
        e.preventDefault();
        setSuggest((s) => ({ ...s, idx: Math.max(s.idx - 1, 0) }));
        return;
      }
      if (e.key === 'Tab') {
        e.preventDefault();
        const item = suggest.items[suggest.idx];
        if (item) {
          if (suggest.type === 'column') insertColumnFromMention(item);
          else insertFunctionCompletion(item);
        }
        return;
      }
      if (e.key === 'Escape') {
        e.preventDefault();
        mentionAnchorRef.current = null;
        setSuggest({ open: false, type: null, items: [], idx: 0, query: '', word: '' });
        return;
      }
      if (suggest.type === 'column' && /^[\s()\[\]{},;]$/.test(e.key)) {
        mentionAnchorRef.current = null;
        setSuggest((s) => ({ ...s, open: false }));
      }
    }

    if (e.key === 'Backspace') {
      const sel = window.getSelection();
      if (sel && sel.rangeCount > 0 && sel.isCollapsed) {
        const range = sel.getRangeAt(0);
        let chipToRemove = null;

        if (range.startOffset === 0 && range.startContainer !== editorRef.current) {
          const prev = range.startContainer.previousSibling;
          if (prev?.dataset?.columnId) chipToRemove = prev;
        } else if (range.startContainer === editorRef.current && range.startOffset > 0) {
          const prev = editorRef.current.childNodes[range.startOffset - 1];
          if (prev?.dataset?.columnId) chipToRemove = prev;
        }

        if (chipToRemove) {
          e.preventDefault();
          chipToRemove.remove();
          isDirtyRef.current = true;
          const raw = serializeEditor(editorRef.current);
          onRawChange(raw);
          setEditorEmpty(!raw.trim());
          return;
        }
      }
    }
  }

  function handleBlur() {
    setSuggest({ open: false, type: null, items: [], idx: 0, query: '', word: '' });
    mentionAnchorRef.current = null;
    isDirtyRef.current = false;
    const raw = serializeEditor(editorRef.current);
    lastSyncedRef.current = raw;
    onFlush(raw);
  }

  function handlePaste(e) {
    e.preventDefault();
    const text = e.clipboardData.getData('text/plain');
    if (!text) return;
    document.execCommand('insertText', false, text);
    isDirtyRef.current = true;
    const raw = serializeEditor(editorRef.current);
    onRawChange(raw);
    setEditorEmpty(!raw.trim());
  }

  const dropdownVisible = suggest.open && suggest.items.length > 0;

  const fnDescMap = React.useMemo(() => {
    const m = {};
    FUNCTION_REFERENCE.forEach((g) => g.items.forEach((fn) => {
      const name = fn.sig.split('(')[0];
      if (name && !m[name]) m[name] = fn.desc;
    }));
    return m;
  }, []);

  return (
    <div style={{ position: 'relative' }}>
      {editorEmpty && !readOnly && (
        <div
          aria-hidden="true"
          style={{
            position: 'absolute',
            top: 0, left: 0, right: 0,
            padding: '6px 8px',
            fontFamily: 'var(--font-mono, "Fira Mono", "Consolas", monospace)',
            fontSize: 12,
            lineHeight: 1.6,
            color: 'var(--text-muted, #9ca3af)',
            pointerEvents: 'none',
            userSelect: 'none',
            whiteSpace: 'pre-wrap',
            zIndex: 0,
          }}
        >
          {placeholder || 'Введите формулу… (@ — вставить колонку)'}
        </div>
      )}

      <div
        ref={editorRef}
        contentEditable={readOnly ? 'false' : 'true'}
        suppressContentEditableWarning
        spellCheck={false}
        data-formula-editor=""
        data-placeholder={placeholder || 'Введите формулу… (@ — вставить колонку)'}
        onInput={handleInput}
        onKeyDown={handleKeyDown}
        onBlur={handleBlur}
        onPaste={handlePaste}
        style={{
          position: 'relative',
          zIndex: 1,
          minHeight: '4.8em',
          padding: '6px 8px',
          fontFamily: 'var(--font-mono, "Fira Mono", "Consolas", monospace)',
          fontSize: 12,
          lineHeight: 1.6,
          whiteSpace: 'pre-wrap',
          overflowWrap: 'break-word',
          wordBreak: 'break-all',
          border: `1px solid ${hasError ? 'var(--danger-500)' : 'var(--border)'}`,
          borderRadius: 6,
          background: readOnly ? 'var(--surface-muted, var(--surface))' : 'var(--surface)',
          color: 'var(--text)',
          outline: 'none',
          cursor: readOnly ? 'default' : 'text',
          overflowY: 'auto',
          maxHeight: 200,
          boxSizing: 'border-box',
          width: '100%',
        }}
      />

      {dropdownVisible && (
        <div
          role="listbox"
          aria-label={suggest.type === 'column' ? 'Выбор колонки' : 'Автодополнение функций'}
          onMouseDown={(e) => e.preventDefault()}
          style={{
            position: 'absolute',
            top: 'calc(100% + 4px)',
            left: 0,
            right: 0,
            background: 'var(--surface)',
            border: '1px solid var(--border)',
            borderRadius: 6,
            boxShadow: '0 4px 20px rgba(0,0,0,0.12)',
            zIndex: 300,
            maxHeight: 220,
            overflowY: 'auto',
          }}
        >
          {suggest.items.map((item, i) => {
            const isCol = suggest.type === 'column';
            const label = isCol ? item.title : item;
            const sub = isCol ? null : fnDescMap[item];
            const active = i === suggest.idx;
            return (
              <div
                key={isCol ? item.id : item}
                role="option"
                aria-selected={active}
                onClick={() => {
                  if (suggest.type === 'column') insertColumnFromMention(item);
                  else insertFunctionCompletion(item);
                }}
                style={{
                  padding: '6px 10px',
                  cursor: 'pointer',
                  background: active ? 'var(--brand-50, #eff6ff)' : 'transparent',
                  borderBottom: i < suggest.items.length - 1 ? '1px solid var(--border)' : 'none',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 1,
                }}
              >
                <span
                  style={{
                    fontSize: 12,
                    fontFamily: 'var(--font-mono, monospace)',
                    fontWeight: 600,
                    color: isCol ? 'var(--brand-700, #1d4ed8)' : 'var(--text)',
                  }}
                >
                  {isCol ? `@ ${label}` : `${label}(`}
                </span>
                {sub && (
                  <span style={{ fontSize: 10, color: 'var(--text-muted)', lineHeight: 1.3 }}>
                    {sub}
                  </span>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
});

export function FormulaEditor({
  value = '',
  onChange,
  onLiveChange,
  columns = [],
  error,
  label,
  hint,
  readOnly = false,
}) {
  const richInputRef = React.useRef(null);
  const [helpOpen, setHelpOpen]   = React.useState(false);

  const [localValue, setLocalValue] = React.useState(value || '');

  React.useEffect(() => {
    setLocalValue(value || '');
  }, [value]);

  const columnIdSet = React.useMemo(
    () => new Set((columns || []).map((c) => String(c.id))),
    [columns],
  );
  const columnKeySet = React.useMemo(
    () => new Set((columns || []).map((c) => c.columnKey).filter(Boolean)),
    [columns],
  );

  const idRefs = React.useMemo(() => extractIdRefs(localValue), [localValue]);

  const unknownIds = React.useMemo(
    () => [...idRefs].filter((id) => !columnIdSet.has(id)),
    [idRefs, columnIdSet],
  );
  const bareIdentifiers = React.useMemo(() => extractIdentifiers(localValue), [localValue]);
  const unknownBareKeys = React.useMemo(
    () => [...bareIdentifiers].filter((k) => !KNOWN_FUNCTIONS.has(k) && !columnKeySet.has(k)),
    [bareIdentifiers, columnKeySet],
  );

  const clientError = [
    unknownIds.length > 0
      ? `Неизвестные колонки: ${unknownIds.map((id) => `{${id}}`).join(', ')}`
      : null,
    unknownBareKeys.length > 0
      ? `Неизвестные идентификаторы: ${unknownBareKeys.join(', ')}`
      : null,
  ].filter(Boolean).join(' · ') || null;

  const displayError = error || clientError;

  function handleChipClick(col) {
    richInputRef.current?.insertChip(col);
  }

  function handleRawChange(raw) {
    setLocalValue(raw);
    if (!readOnly && onLiveChange) onLiveChange(raw);
  }

  const pickableCols = (columns || []).filter((c) => c.kind !== 'SYSTEM');

  const helpButton = (
    <button
      type="button"
      onClick={() => setHelpOpen(true)}
      title="Справка по функциям"
      style={{
        fontSize: 10,
        fontWeight: 700,
        color: 'var(--text-muted)',
        border: '1px solid var(--border)',
        borderRadius: '50%',
        width: 15,
        height: 15,
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        lineHeight: 1,
        background: 'var(--surface)',
        cursor: 'pointer',
        padding: 0,
        flexShrink: 0,
      }}
    >
      ?
    </button>
  );

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
      {label ? (
        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          <span style={{ fontSize: 12, fontWeight: 700, color: 'var(--text-muted)' }}>{label}</span>
          {helpButton}
        </div>
      ) : (
        <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
          {helpButton}
        </div>
      )}

      <FormulaRichInput
        ref={richInputRef}
        value={value}
        onRawChange={handleRawChange}
        onFlush={(raw) => !readOnly && onChange && onChange(raw)}
        columns={columns}
        readOnly={readOnly}
        hasError={!!displayError}
        placeholder="Введите формулу… (@ — вставить колонку)"
      />

      {(displayError || hint) && (
        <div style={{
          fontSize: 11,
          color: displayError ? 'var(--danger-500)' : 'var(--text-muted)',
          lineHeight: 1.4,
        }}>
          {displayError || hint}
        </div>
      )}

      {pickableCols.length > 0 && !readOnly && (
        <div>
          <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--text-muted)', marginBottom: 4 }}>
            Вставить колонку
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 4 }}>
            {pickableCols.map((c) => {
              const isUsed = idRefs.has(String(c.id));
              return (
                <button
                  key={c.id}
                  type="button"
                  title={`Вставить «${c.title}» в формулу`}
                  onClick={() => handleChipClick(c)}
                  style={{
                    padding: '3px 8px',
                    fontSize: 12,
                    border: `1px solid ${isUsed ? 'var(--brand-300, #93c5fd)' : 'var(--border)'}`,
                    borderRadius: 4,
                    background: isUsed ? 'var(--brand-50, #eff6ff)' : 'var(--surface)',
                    color: isUsed ? 'var(--brand-700, #1d4ed8)' : 'var(--text)',
                    cursor: 'pointer',
                    whiteSpace: 'nowrap',
                    lineHeight: 1.4,
                  }}
                >
                  {c.title}
                </button>
              );
            })}
          </div>
        </div>
      )}

      {helpOpen && <FormulaHelpModal onClose={() => setHelpOpen(false)} />}
    </div>
  );
}

function FormulaHelpModal({ onClose }) {
  React.useEffect(() => {
    function onKey(e) { if (e.key === 'Escape') onClose(); }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Справочник функций формул"
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 9999,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      <div
        onClick={onClose}
        style={{ position: 'absolute', inset: 0, background: 'rgba(0,0,0,0.4)' }}
      />
      <div
        style={{
          position: 'relative',
          zIndex: 1,
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: 12,
          boxShadow: '0 8px 40px rgba(0,0,0,0.18)',
          width: 540,
          maxWidth: '95vw',
          maxHeight: '80vh',
          display: 'flex',
          flexDirection: 'column',
          overflow: 'hidden',
        }}
      >
        <div style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          padding: '14px 18px 10px',
          borderBottom: '1px solid var(--border)',
          flexShrink: 0,
        }}>
          <div>
            <div style={{ fontWeight: 800, fontSize: 15 }}>Справочник функций</div>
            <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>
              Введите{' '}
              <code style={{ fontSize: 11, fontFamily: 'var(--font-mono)' }}>@</code>
              {' '}для вставки колонки по названию, или кликните чип снизу.
              Знак{' '}
              <code style={{ fontSize: 11, fontFamily: 'var(--font-mono)' }}>=</code>
              {' '}писать не нужно.
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            style={{
              background: 'none',
              border: 'none',
              fontSize: 20,
              lineHeight: 1,
              cursor: 'pointer',
              color: 'var(--text-muted)',
              padding: '0 4px',
            }}
          >
            ×
          </button>
        </div>

        <div style={{
          overflowY: 'auto',
          padding: '12px 18px 18px',
          display: 'flex',
          flexDirection: 'column',
          gap: 16,
        }}>
          {FUNCTION_REFERENCE.map((group) => (
            <div key={group.category}>
              <div style={{
                fontSize: 10,
                fontWeight: 800,
                letterSpacing: '.08em',
                textTransform: 'uppercase',
                color: 'var(--brand-600)',
                marginBottom: 6,
              }}>
                {group.category}
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                {group.items.map((fn) => (
                  <div
                    key={fn.sig}
                    style={{
                      display: 'grid',
                      gridTemplateColumns: '200px 1fr',
                      gap: 10,
                      alignItems: 'baseline',
                    }}
                  >
                    <code style={{
                      fontSize: 12,
                      fontFamily: 'var(--font-mono, monospace)',
                      color: 'var(--text)',
                      background: 'var(--surface-muted, var(--surface))',
                      border: '1px solid var(--border)',
                      borderRadius: 4,
                      padding: '2px 6px',
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                    }}>
                      {fn.sig}
                    </code>
                    <span style={{ fontSize: 12, color: 'var(--text-muted)', lineHeight: 1.4 }}>
                      {fn.desc}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
