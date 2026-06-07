import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useCoreData, findById, currentVersion } from '../shared/store';
import { fullName, label, relativeTime, resolveActiveTerm, formatTerm } from '../shared/constants';
import {
  Badge, Button, ButtonLink, Card, CardBody, CardHeader,
  EmptyState, ErrorPanel, LoadingState, Tag,
} from '../shared/ui';
import { Icon } from '../shared/icons';

function OfferingTile({ offering, groups, statementsCount }) {
  const examLabel = offering.examType ? label(offering.examType, 'examType') : null;
  const examTone =
    offering.examType === 'EXAM' ? 'danger' :
    offering.examType === 'PASS' ? 'success' :
    'brand';
  return (
    <div className="offering-tile">
      <div className="ot-head">
        <div className="ot-title">
          <h3>{offering.title}</h3>
          <div className="small">{offering.faculty || '—'}</div>
        </div>
        {examLabel && <Badge tone={examTone} value={examLabel} />}
      </div>
      <div className="ot-meta">
        <span className="small">Группы:</span>
        {groups.length === 0 && <span className="small muted">не назначены</span>}
        {groups.map((g) => <Tag key={g.id}>{g.code}</Tag>)}
      </div>
      <div className="ot-footer">
        <span className="small muted">Ведомостей: {statementsCount}</span>
        <ButtonLink
          to={`/statements/generate?offeringId=${offering.id}`}
          tone="primary" size="sm" icon="wand">
          Собрать ведомость
        </ButtonLink>
      </div>
    </div>
  );
}

export function DashboardPage() {
  const { user } = useAuth();
  const { data, loading, error } = useCoreData();
  const navigate = useNavigate();

  const hour = new Date().getHours();
  const greeting =
    hour < 6  ? 'Доброй ночи' :
    hour < 12 ? 'Доброе утро' :
    hour < 18 ? 'Добрый день' : 'Добрый вечер';

  const teacherId = user?.teacherId ?? user?.id ?? null;

  const { semester: activeSemester, academicYear: activeYear } = React.useMemo(
    () => resolveActiveTerm(data.offerings),
    [data.offerings],
  );

  const termLabel = formatTerm({ semester: activeSemester, academicYear: activeYear });

  const myOfferings = React.useMemo(() => data.offerings.filter((o) => {
    const mine = teacherId == null || o.teacherId == null || String(o.teacherId) === String(teacherId);
    const termMatch = o.semester === activeSemester && o.academicYear === activeYear;
    return mine && termMatch;
  }), [data.offerings, teacherId, activeSemester, activeYear]);

  const statementsByOffering = React.useMemo(() => {
    const map = new Map();
    data.statements.forEach((s) => {
      map.set(s.offeringId, (map.get(s.offeringId) || 0) + 1);
    });
    return map;
  }, [data.statements]);

  const continueItems = React.useMemo(() => [...data.statements]
    .filter((s) => s.status === 'DRAFT' || s.status === 'COMPILED')
    .sort((a, b) => new Date(b.updatedAt || b.createdAt) - new Date(a.updatedAt || a.createdAt))
    .slice(0, 3),
  [data.statements]);

  const recentStatements = React.useMemo(() => [...data.statements]
    .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
    .slice(0, 5),
  [data.statements]);

  const semesterStatements = React.useMemo(
    () => data.statements.filter((s) => {
      const offering = data.offerings.find((o) => o.id === s.offeringId);
      return offering && offering.semester === activeSemester && offering.academicYear === activeYear;
    }),
    [data.statements, data.offerings, activeSemester, activeYear],
  );

  const semesterStats = {
    offerings:  myOfferings.length,
    statements: semesterStatements.length,
    exported:   semesterStatements.filter((s) => s.status === 'EXPORTED' || s.status === 'SYNCED').length,
  };

  if (loading && data.offerings.length === 0 && data.students.length === 0) {
    return (
      <div className="page-container">
        <LoadingState />
      </div>
    );
  }

  return (
    <div className="page-container">
      <section className="dashboard-hero compact">
        <div className="hero-text">
          <div className="hero-eyebrow">
            Кабинет преподавателя · {termLabel}
          </div>
          <h1>{greeting}, {fullName(user).split(' ')[0]}.</h1>
          <p>Соберите ведомость: выберите дисциплину, шаблон и табличную систему для экспорта</p>
        </div>
        <div className="hero-actions">
          <Button tone="primary" size="lg" icon="wand"
            onClick={() => navigate('/statements/generate')}>
            Собрать ведомость
          </Button>
        </div>
      </section>

      <ErrorPanel error={error} title="Не удалось загрузить данные" />

      {continueItems.length > 0 && (
        <Card>
          <CardHeader icon="wand" title="Продолжить работу"
            actions={
              <ButtonLink to="/statements" tone="ghost" size="sm" iconAfter="arrowRight">
                Все ведомости
              </ButtonLink>
            }
          />
          <div className="continue-list">
            {continueItems.map((s) => {
              const offering = findById(data.offerings, s.offeringId);
              return (
                <Link key={s.id} to={`/statements/${s.id}`} className="continue-row">
                  <div className="cr-main">
                    <div className="cr-title">{s.title}</div>
                    <div className="cr-meta small">
                      {offering?.title || '—'} · {relativeTime(s.updatedAt || s.createdAt)}
                    </div>
                  </div>
                  <Badge value={s.status} />
                  <Icon name="arrowRight" size={16} />
                </Link>
              );
            })}
          </div>
        </Card>
      )}

      <div className="dashboard-main">

        <section className="dashboard-col dashboard-col--main">
          <Card>
            <CardHeader icon="book" title="Мои дисциплины"
              actions={
                <ButtonLink to="/academic/offerings" tone="ghost" size="sm" iconAfter="arrowRight">
                  Все
                </ButtonLink>
              }
            />
            {myOfferings.length === 0 ? (
              <CardBody>
                <EmptyState
                  icon="book"
                  title="На этот семестр нет дисциплин"
                  description="Создайте дисциплину, прикрепите группы и соберите ведомость."
                  action={
                    <ButtonLink to="/academic/offerings" tone="primary" icon="plus">
                      Создать дисциплину
                    </ButtonLink>
                  }
                />
              </CardBody>
            ) : (
              <div className="offering-tile-grid">
                {myOfferings.map((o) => (
                  <OfferingTile
                    key={o.id}
                    offering={o}
                    groups={data.groups.filter((g) => (o.groupIds || []).includes(g.id))}
                    statementsCount={statementsByOffering.get(o.id) || 0}
                  />
                ))}
              </div>
            )}
          </Card>
        </section>

        <aside className="dashboard-col dashboard-col--side">

          <Card>
            <CardHeader icon="statements" title="Последние ведомости"
              actions={
                <ButtonLink to="/statements" tone="ghost" size="sm" iconAfter="arrowRight">
                  Все
                </ButtonLink>
              }
            />
            {recentStatements.length ? (
              <div className="recent-list">
                {recentStatements.map((statement) => {
                  const offering = findById(data.offerings, statement.offeringId);
                  const template = findById(data.templates, statement.templateId);
                  const version = currentVersion(data, template);
                  return (
                    <Link key={statement.id} to={`/statements/${statement.id}`} className="recent-row">
                      <div className="rr-icon">
                        <Icon name="spreadsheet" size={16} />
                      </div>
                      <div>
                        <div className="rr-title">{statement.title}</div>
                        <div className="rr-meta small">
                          {offering?.title || '—'} · {version ? `v${version.number}` : 'версия —'} · {relativeTime(statement.createdAt)}
                        </div>
                      </div>
                      <Badge value={statement.status} />
                    </Link>
                  );
                })}
              </div>
            ) : (
              <CardBody>
                <div className="small">Ведомости появятся после первой сборки.</div>
              </CardBody>
            )}
          </Card>

          <Card>
            <CardHeader icon="sigma" title="За этот семестр" />
            <CardBody>
              <dl className="semester-summary">
                <div><dt>Дисциплин</dt><dd>{semesterStats.offerings}</dd></div>
                <div><dt>Ведомостей собрано</dt><dd>{semesterStats.statements}</dd></div>
                <div><dt>Экспортировано</dt><dd>{semesterStats.exported}</dd></div>
              </dl>
            </CardBody>
          </Card>

        </aside>
      </div>

    </div>
  );
}
