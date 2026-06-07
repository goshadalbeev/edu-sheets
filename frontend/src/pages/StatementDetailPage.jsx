import React from 'react';
import { useParams } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useCoreData, findById } from '../shared/store';
import { formatDate, label, relativeTime } from '../shared/constants';
import {
  Badge, Button, ButtonLink, Card, CardBody, CardHeader, EmptyState,
  ErrorPanel, KeyValueList, LoadingState, PageHeader, Tabs, Tag,
} from '../shared/ui';
import { Icon } from '../shared/icons';

export function StatementDetailPage() {
  const { statementId } = useParams();
  const { api } = useAuth();
  const { data, loading, error, refetch } = useCoreData();

  const [structure, setStructure] = React.useState(null);
  const [structureError, setStructureError] = React.useState(null);
  const [structureLoading, setStructureLoading] = React.useState(true);

  const [exports, setExports] = React.useState([]);
  const [exportsError, setExportsError] = React.useState(null);
  const [exportsLoading, setExportsLoading] = React.useState(true);

  const [busy, setBusy] = React.useState(false);
  const [sheetId, setSheetId] = React.useState(null);
  const [syncBusy, setSyncBusy] = React.useState(false);
  const [syncToast, setSyncToast] = React.useState(null);

  const statement = findById(data.statements, statementId);
  const offering = findById(data.offerings, statement?.offeringId);
  const template = findById(data.templates, statement?.templateId);
  const version = findById(data.versions, statement?.versionId);
  const canUpdateTemplateContent = version?.status === 'PUBLISHED' && !template?.isSystem;

  const loadStructure = React.useCallback(async () => {
    if (!statementId) return;
    setStructureLoading(true);
    setStructureError(null);
    try {
      const res = await api.core.statements.structure(statementId);
      setStructure(res);
      if (!sheetId && res?.sheets?.[0]) setSheetId(res.sheets[0].id);
    } catch (err) {
      setStructureError(err);
    } finally {
      setStructureLoading(false);
    }
  }, [api, statementId, sheetId]);

  const loadExports = React.useCallback(async () => {
    if (!statementId) return;
    setExportsLoading(true);
    setExportsError(null);
    try {
      const res = await api.core.statements.exports(statementId);
      setExports(res || []);
    } catch (err) {
      setExportsError(err);
    } finally {
      setExportsLoading(false);
    }
  }, [api, statementId]);

  React.useEffect(() => { loadStructure(); }, [loadStructure]);
  React.useEffect(() => { loadExports(); }, [loadExports]);

  const latestExport = exports
    .slice()
    .sort((a, b) => new Date(b.updatedAt || 0) - new Date(a.updatedAt || 0))[0] ?? null;
  const hasSuccessfulExport = !!latestExport?.externalUrl;

  const pendingJob = data.exports.find(
    (j) => String(j.statementId) === String(statementId) &&
           (j.status === 'QUEUED' || j.status === 'RUNNING'),
  ) ?? null;

  const recentFailedJob = pendingJob ? null : (
    data.exports
      .filter((j) => String(j.statementId) === String(statementId) && j.status === 'FAILED')
      .sort((a, b) => new Date(b.requestedAt || 0) - new Date(a.requestedAt || 0))[0] ?? null
  );

  React.useEffect(() => {
    if (!pendingJob) return;
    const id = setInterval(() => Promise.all([loadExports(), refetch()]), 5000);
    return () => clearInterval(id);
  }, [pendingJob, loadExports, refetch]);

  const sheet = structure?.sheets?.find((s) => s.id === sheetId) || structure?.sheets?.[0];

  async function doExport() {
    setBusy(true);
    try {
      await api.core.statements.export(statement.id, {
        statementInstanceId: statement.id,
        providerType: statement.providerType,
        requestedBy: statement.createdBy || null,
      });
      await Promise.all([loadExports(), refetch()]);
    } catch (err) {
      setExportsError(err);
    } finally {
      setBusy(false);
    }
  }

  async function syncFromGoogle() {
    setSyncBusy(true);
    setSyncToast(null);
    try {
      const res = await api.core.statements.syncFromGoogle(statement.id);
      const count = res?.appliedCount ?? 0;
      setSyncToast(`Применено ${count} значений из Google Sheets`);
      setTimeout(() => setSyncToast(null), 4000);
      await Promise.all([loadExports(), refetch()]);
    } catch (err) {
      setExportsError(err);
    } finally {
      setSyncBusy(false);
    }
  }

  if (loading && !statement) {
    return <div className="page-container"><LoadingState /></div>;
  }

  if (!statement) {
    return (
      <div className="page-container">
        <Card>
          <EmptyState
            icon="statements"
            title="Ведомость не найдена"
            description="Возможно, она была удалена."
            action={<ButtonLink to="/statements" icon="arrowLeft">К списку</ButtonLink>}
          />
        </Card>
      </div>
    );
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Ведомость"
        eyebrowIcon="statements"
        title={statement.title}
        description={<>Ведомость, собранная из шаблона <strong>{template?.title || '—'}</strong> и дисциплины <strong>{offering?.title || '—'}</strong>.</>}
        actions={
          <>
            <ButtonLink to="/statements" icon="arrowLeft">К списку</ButtonLink>
            {canUpdateTemplateContent && (
              <ButtonLink to={`/template-versions/${version.id}`} tone="secondary" icon="edit">
                Обновить шаблон
              </ButtonLink>
            )}
            <Button
              tone="secondary"
              icon="sync"
              disabled={syncBusy || !hasSuccessfulExport}
              onClick={syncFromGoogle}
            >
              {syncBusy ? 'Забираем данные…' : 'Забрать данные таблицы'}
            </Button>
          </>
        }
      />

      <ErrorPanel error={error || structureError || exportsError} />

      <div className="statement-layout">
        <div style={{ display: 'grid', gap: 20 }}>
          <Card>
            <CardHeader
              icon="info"
              title="Общая информация"
              description="Данные ведомости"
              actions={<Badge value={statement.status} dot />}
            />
            <CardBody>
              <KeyValueList
                items={[
                  { label: 'Дисциплина', value: offering?.title || '—' },
                  { label: 'Учебный год', value: offering?.academicYear || '—' },
                  { label: 'Семестр', value: label(offering?.semester, 'semester') },
                  { label: 'Аттестация', value: label(offering?.examType, 'examType') },
                  { label: 'Шаблон', value: template?.title || '—' },
                  { label: 'Версия', value: version ? <Tag icon="layers">v{version.number}</Tag> : '—' },
                  ...(canUpdateTemplateContent ? [{
                    label: 'Правки шаблона',
                    value: <ButtonLink size="sm" tone="secondary" icon="edit" to={`/template-versions/${version.id}`}>Обновить содержимое</ButtonLink>,
                  }] : []),
                  { label: 'Система', value: <Tag icon="spreadsheet">{label(statement.providerType, 'providerType')}</Tag> },
                  { label: 'Собрано', value: formatDate(statement.createdAt) },
                  { label: 'Автор', value: statement.createdBy || '—' },
                ]}
              />
            </CardBody>
          </Card>

          <Card>
            <div style={{ padding: '10px 12px', borderBottom: '1px solid var(--border)', display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
              <Tabs
                value={sheet?.id || null}
                onChange={setSheetId}
                options={(structure?.sheets || []).map((s) => ({
                  value: s.id,
                  label: s.title,
                  icon: 'sheet',
                  count: s.columnBindings?.length || 0,
                }))}
                variant="pill"
              />
              {sheet && (
                <Tag icon="rows">{sheet.rows?.length || 0} строк</Tag>
              )}
            </div>
            {structureLoading ? (
              <LoadingState title="Загрузка структуры" description="Собираем студентов и столбцы…" />
            ) : sheet ? (
              <RuntimePreview sheet={sheet} />
            ) : (
              <EmptyState icon="sheet" title="Нет данных" description="Ведомость пока не содержит листов." />
            )}
          </Card>
        </div>

        <Card className="exports-card">
          <CardHeader
            icon="spreadsheet"
            title="Google Sheets"
            description={label(statement.providerType, 'providerType')}
          />

          {exportsLoading ? (
            <CardBody>
              <LoadingState title="Загрузка" description="Проверяем статус экспорта…" />
            </CardBody>

          ) : pendingJob ? (
            <CardBody>
              <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12, padding: '8px 0' }}>
                <LoadingState title="Идёт экспорт…"/>
                <Badge value={pendingJob.status} dot />
              </div>
            </CardBody>

          ) : hasSuccessfulExport ? (
            <CardBody>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: 'var(--success-700, #15803d)', fontSize: 13 }}>
                  <Icon name="checkCircle" size={14} />
                  <span>Экспортировано {relativeTime(latestExport.updatedAt)}</span>
                </div>
                <a
                  href={latestExport.externalUrl}
                  target="_blank"
                  rel="noreferrer"
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    gap: 8,
                    padding: '13px 16px',
                    background: 'var(--brand-600, #1a73e8)',
                    color: '#fff',
                    borderRadius: 8,
                    fontWeight: 700,
                    fontSize: 14,
                    textDecoration: 'none',
                    boxShadow: '0 1px 4px rgba(0,0,0,.18)',
                  }}
                >
                  <Icon name="spreadsheet" size={16} />
                  Открыть в Google Sheets
                  <Icon name="externalLink" size={13} />
                </a>
              </div>
            </CardBody>

          ) : recentFailedJob ? (
            <CardBody>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: 'var(--danger-600, #dc2626)', fontWeight: 600, fontSize: 13 }}>
                  <Icon name="xCircle" size={14} />
                  Ошибка экспорта
                </div>
                {recentFailedJob.errorMessage && (
                  <div style={{ color: 'var(--text-muted)', fontSize: 12, lineHeight: 1.5 }}>
                    {recentFailedJob.errorMessage}
                  </div>
                )}
                <Button tone="primary" icon="export" disabled={busy} onClick={doExport}>
                  {busy ? 'Запуск…' : 'Попробовать снова'}
                </Button>
              </div>
            </CardBody>

          ) : (
            <CardBody>
              <EmptyState
                icon="export"
                title="Не экспортировано"
                description="Ведомость ещё не выгружена в Google Sheets."
                action={
                  <Button tone="primary" icon="export" disabled={busy} onClick={doExport}>
                    {busy ? 'Запуск…' : 'Экспортировать'}
                  </Button>
                }
              />
            </CardBody>
          )}
        </Card>
      </div>
      {syncToast && (
        <div style={{
          position: 'fixed', bottom: 24, right: 24, zIndex: 9999,
          background: 'var(--success-50, #f0fdf4)',
          border: '1px solid var(--success-200, #bbf7d0)',
          borderRadius: 10, padding: '12px 20px',
          color: 'var(--success-800, #166534)',
          fontWeight: 600, fontSize: 14,
          boxShadow: '0 4px 20px rgba(0,0,0,.12)',
          display: 'flex', alignItems: 'center', gap: 8,
        }}>
          ✓ {syncToast}
        </div>
      )}
    </div>
  );
}

function RuntimePreview({ sheet }) {
  const columns = [...(sheet.columnBindings || [])].sort((a, b) => a.columnOrder - b.columnOrder);
  const rows = [...(sheet.rows || [])].sort((a, b) => a.rowOrder - b.rowOrder);

  if (columns.length === 0 || rows.length === 0) {
    return (
      <CardBody>
        <EmptyState icon="sheet" title="Нет данных" description="Для этой ведомости ещё не заполнены строки или столбцы." />
      </CardBody>
    );
  }

  return (
    <div style={{
      overflow: 'auto',
      maxHeight: '520px',
      borderTop: '1px solid var(--border)',
    }}>
      <table className="sheet-preview" style={{ width: 'max-content', minWidth: '100%' }}>
        <thead>
          <tr>
            {columns.map((column, idx) => (
              <th
                key={column.id}
                className={[
                  idx === 0 ? 'sticky-col' : '',
                  `kind-${(column.columnKind || '').toLowerCase().replace('_', '-').replace('field', '')}`,
                ].filter(Boolean).join(' ')}
              >
                <div className="th-head">
                  <div className="th-title">{column.titleSnapshot}</div>
                  <div className="th-meta" style={{ fontSize: 10, color: 'var(--text-muted)', fontWeight: 500 }}>
                    {label(column.columnKind, 'columnKind')}
                  </div>
                </div>
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.id}>
              {columns.map((column, idx) => (
                <td
                  key={column.id}
                  className={[
                    idx === 0 ? 'sticky-col' : '',
                    column.columnKind === 'CONTROL' || column.columnKind === 'INDICATOR' ? 'num' : '',
                  ].filter(Boolean).join(' ')}
                >
                  {idx === 0 ? row.displayLabel : ''}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
