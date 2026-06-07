import React from 'react';
import { Link } from 'react-router-dom';
import { useCoreData, findById } from '../shared/store';
import { label, formatDate, relativeTime } from '../shared/constants';
import {
  Badge, Card, CardBody, CardHeader, EmptyState, ErrorPanel,
  LoadingState, PageHeader, SearchBox, SegmentedControl, StatCard,
} from '../shared/ui';
import { Icon } from '../shared/icons';
export function ExportJobsPage() {
  const { data, loading, error, reload } = useCoreData();
  const [query, setQuery] = React.useState('');
  const [filter, setFilter] = React.useState('ALL');

  const hasActive = data.exports.some((j) => j.status === 'QUEUED' || j.status === 'RUNNING');
  React.useEffect(() => {
    if (!hasActive) return;
    const id = setInterval(() => reload?.(), 5000);
    return () => clearInterval(id);
  }, [hasActive, reload]);

  const filtered = data.exports
    .slice()
    .sort((a, b) => new Date(b.requestedAt) - new Date(a.requestedAt))
    .filter((job) => {
      if (filter !== 'ALL' && job.status !== filter) return false;
      const q = query.trim().toLowerCase();
      if (!q) return true;
      const statement = findById(data.statements, job.statementId);
      return (statement?.title || '').toLowerCase().includes(q) || String(job.id).includes(q);
    });

  const counts = {
    total: data.exports.length,
    succeeded: data.exports.filter((j) => j.status === 'SUCCEEDED').length,
    failed: data.exports.filter((j) => j.status === 'FAILED').length,
    running: data.exports.filter((j) => j.status === 'RUNNING' || j.status === 'QUEUED').length,
  };

  if (loading && data.exports.length === 0) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Экспорт"
        eyebrowIcon="export"
        title="Задачи экспорта"
        description="Выгрузка ведомостей в Google Sheets."
      />

      <ErrorPanel error={error} />

      <div className="grid cols-4">
        <StatCard tone="brand" icon="export" label="Всего задач" value={counts.total} />
        <StatCard tone="raw" icon="checkCircle" label="Готово" value={counts.succeeded} />
        <StatCard tone="cell" icon="clock" label="В процессе" value={counts.running} />
        <StatCard tone="col" icon="xCircle" label="Ошибки" value={counts.failed} />
      </div>

      <Card>
        <div className="toolbar" style={{ padding: '14px 18px' }}>
          <SearchBox value={query} onChange={setQuery} placeholder="Поиск по ведомости или ID" />
          <div className="spacer" />
          <SegmentedControl
            value={filter}
            onChange={setFilter}
            options={[
              { value: 'ALL', label: 'Все' },
              { value: 'SUCCEEDED', label: 'Готово' },
              { value: 'RUNNING', label: 'В процессе' },
              { value: 'FAILED', label: 'Ошибка' },
            ]}
          />
        </div>

        {filtered.length === 0 ? (
          <EmptyState
            icon="export"
            title={query ? 'Ничего не найдено' : 'Нет задач экспорта'}
            description={query ? 'Попробуйте иначе сформулировать запрос.' : 'Запустите экспорт из карточки ведомости.'}
          />
        ) : (
          <CardBody>
            <div className="timeline" style={{ maxHeight: 560, overflowY: 'auto' }}>
              {filtered.map((job) => {
                const statement = findById(data.statements, job.statementId);
                const tone = job.status === 'SUCCEEDED'
                  ? 'success'
                  : job.status === 'FAILED'
                    ? 'danger'
                    : (job.status === 'RUNNING' || job.status === 'QUEUED')
                      ? ''
                      : 'muted';
                return (
                  <div className={`timeline-item ${tone}`} key={job.id}>
                    <div className="ti-time">{formatDate(job.requestedAt)} · {relativeTime(job.requestedAt)}</div>
                    <div className="ti-title" style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                      <Icon name="spreadsheet" size={16} style={{ color: 'var(--brand-600)' }} />
                      <span>{label(job.providerType, 'providerType')}</span>
                      <Badge value={job.status} dot />
                      {job.attemptCount > 1 && <Badge tone="muted">попытка {job.attemptCount}</Badge>}
                      {job.status === 'SUCCEEDED' && job.externalUrl && (
                        <a
                          href={job.externalUrl}
                          target="_blank"
                          rel="noopener noreferrer"
                          style={{ color: 'var(--brand-600)', fontSize: 13, display: 'flex', alignItems: 'center', gap: 4 }}
                        >
                          <Icon name="externalLink" size={13} />
                          Открыть в Google
                        </a>
                      )}
                    </div>
                    <div className="ti-body">
                      {statement ? (
                        <Link to={`/statements/${statement.id}`} style={{ color: 'var(--brand-600)', fontWeight: 600 }}>
                          {statement.title}
                        </Link>
                      ) : (
                        <span>Ведомость #{job.statementId}</span>
                      )}
                      {job.requestedBy && <> · инициатор {job.requestedBy}</>}
                      {job.errorMessage && (
                        <div style={{ color: 'var(--danger-500, #c22929)', marginTop: 4, fontSize: 12 }}>
                          {job.errorMessage}
                        </div>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </CardBody>
        )}
      </Card>
    </div>
  );
}
