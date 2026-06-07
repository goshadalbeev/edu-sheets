import React from 'react';
import { Link } from 'react-router-dom';
import { useCoreData, findById, currentVersion } from '../shared/store';
import { label, formatDate, relativeTime } from '../shared/constants';
import {
  Badge, ButtonLink, Card, CardBody, EmptyState, ErrorPanel,
  LoadingState, PageHeader, SearchBox, SegmentedControl,
  StatCard, Table, Tag,
} from '../shared/ui';
import { RowActions } from './_shared';

export function StatementsPage() {
  const { data, loading, error } = useCoreData();
  const [query, setQuery] = React.useState('');
  const [view, setView] = React.useState('cards');

  const visible = data.statements.filter((s) => {
    const q = query.trim().toLowerCase();
    if (!q) return true;
    const offering = findById(data.offerings, s.offeringId);
    return (s.title || '').toLowerCase().includes(q)
      || (offering?.title || '').toLowerCase().includes(q);
  });

  const counts = {
    total: data.statements.length,
    exported: data.statements.filter((s) => s.status === 'EXPORTED' || s.status === 'SYNCED').length,
    compiled: data.statements.filter((s) => s.status === 'COMPILED').length,
  };

  if (loading && data.statements.length === 0) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Ведомости"
        eyebrowIcon="statements"
        title="Сгенерированные ведомости"
        actions={
          <ButtonLink to="/statements/generate" tone="primary" icon="wand">
            Собрать новую
          </ButtonLink>
        }
      />

      <ErrorPanel error={error} />

      <div className="grid cols-3">
        <StatCard tone="brand" icon="statements" label="Ведомостей" value={counts.total} />
        <StatCard tone="gen" icon="export" label="Экспортировано" value={counts.exported} />
        <StatCard tone="cell" icon="wand" label="Собрано" value={counts.compiled} />
      </div>

      <Card>
        <div className="toolbar" style={{ padding: '14px 18px' }}>
          <SearchBox value={query} onChange={setQuery} placeholder="Поиск по названию и дисциплине" />
          <div className="spacer" />
          <SegmentedControl
            value={view}
            onChange={setView}
            options={[
              { value: 'cards', label: 'Карточки', icon: 'grid' },
              { value: 'table', label: 'Таблица', icon: 'table' },
            ]}
          />
        </div>

        {visible.length === 0 ? (
          <EmptyState
            icon="statements"
            title={query ? 'Ничего не найдено' : 'Ведомостей ещё нет'}
            description={query ? 'Измените запрос' : 'Соберите первую ведомость из шаблона и дисциплины.'}
            action={!query && (
              <ButtonLink to="/statements/generate" tone="primary" icon="wand">Собрать ведомость</ButtonLink>
            )}
          />
        ) : view === 'cards' ? (
          <CardBody>
            <div style={{ maxHeight: 520, overflowY: 'auto', paddingRight: 4 }}>
            <div className="grid auto-340">
              {visible.map((statement) => {
                const offering = findById(data.offerings, statement.offeringId);
                const template = findById(data.templates, statement.templateId);
                const version = currentVersion(data, template);
                return (
                  <Link
                    key={statement.id}
                    to={`/statements/${statement.id}`}
                    style={{
                      display: 'grid', gap: 10, padding: 18,
                      border: '1px solid var(--border)',
                      borderRadius: 14,
                      background: 'var(--surface)',
                      transition: 'all .16s ease',
                    }}
                    className="hoverable"
                  >
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                      <Tag icon="statements">Ведомость</Tag>
                      <Badge value={statement.status} dot />
                    </div>
                    <h3 style={{ fontSize: 16 }}>{statement.title}</h3>
                    <div className="small">{offering?.title || '—'}</div>
                    <div className="pill-stack">
                      {version && <Tag icon="layers">v{version.number}</Tag>}
                      <Tag icon="spreadsheet">{label(statement.providerType, 'providerType')}</Tag>
                      <Tag icon="clock">{relativeTime(statement.createdAt)}</Tag>
                    </div>
                  </Link>
                );
              })}
            </div>
            </div>
          </CardBody>
        ) : (
          <div style={{ maxHeight: 520, overflowY: 'auto' }}>
          <Table headers={['#', 'Название', 'Дисциплина', 'Шаблон', 'Статус', 'Система', 'Дата', { label: 'Действия', align: 'right' }]}>
            {visible.map((statement) => {
              const offering = findById(data.offerings, statement.offeringId);
              const template = findById(data.templates, statement.templateId);
              return (
                <tr key={statement.id}>
                  <td className="mono-cell" style={{ color: 'var(--text-muted)' }}>#{statement.id}</td>
                  <td style={{ fontWeight: 600 }}>{statement.title}</td>
                  <td>{offering?.title || '—'}</td>
                  <td>{template?.title || '—'}</td>
                  <td><Badge value={statement.status} dot /></td>
                  <td><Tag icon="spreadsheet">{label(statement.providerType, 'providerType')}</Tag></td>
                  <td className="mono-cell">{formatDate(statement.createdAt)}</td>
                  <td className="td-actions">
                    <RowActions>
                      <ButtonLink size="sm" icon="eye" to={`/statements/${statement.id}`}>Открыть</ButtonLink>
                    </RowActions>
                  </td>
                </tr>
              );
            })}
          </Table>
          </div>
        )}
      </Card>
    </div>
  );
}
