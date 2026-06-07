import React from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useCoreData, useForm, findById } from '../shared/store';
import { fullName, label, relativeTime } from '../shared/constants';
import {
  Alert, Badge, Button, ButtonLink, Card, CardBody, CardHeader, EmptyState,
  ErrorPanel, IconButton, LoadingState, PageHeader, SearchBox, SegmentedControl,
  Table, TextArea, TextInput,
} from '../shared/ui';
import { Icon } from '../shared/icons';
import { useUrlState } from '../shared/useUrlState';
import { FormModal, RowActions } from './_shared';

function formatDate(dateStr) {
  if (!dateStr) return '—';
  try {
    return new Date(dateStr).toLocaleDateString('ru-RU', {
      day: 'numeric', month: 'long', year: 'numeric',
    });
  } catch {
    return dateStr;
  }
}

function versionLabel(version) {
  if (!version) return '—';
  const date = formatDate(version.createdAt);
  const author = version.createdBy ? ` · ${version.createdBy}` : '';
  return `Редакция от ${date}${author}`;
}

function emptyTabTitle(tab, q) {
  if (q) return 'Ничего не найдено';
  switch (tab) {
    case 'working':   return 'Нет шаблонов в работе';
    case 'published': return 'Нет опубликованных шаблонов';
    case 'archived':  return 'Архив пуст';
    case 'active':
    default:          return 'Нет активных шаблонов';
  }
}

function emptyTabDescription(tab, q) {
  if (q) return 'Попробуйте изменить поисковый запрос или очистить фильтр.';
  switch (tab) {
    case 'working':   return 'Все шаблоны опубликованы, черновиков нет.';
    case 'published': return 'Ни один шаблон ещё не опубликован. Дозаполните черновик и опубликуйте его.';
    case 'archived':  return 'В архиве пока ничего нет.';
    case 'active':
    default:          return 'Все шаблоны в архиве. Переключитесь на вкладку «Архив».';
  }
}

function TemplateCardAction({ template, allVersions, onRefetch }) {
  const { api, user } = useAuth();
  const navigate = useNavigate();
  const [busy, setBusy] = React.useState(false);
  const [err, setErr] = React.useState(null);

  const templateVersions = allVersions.filter((v) => v.templateId === template.id);
  const drafts = templateVersions.filter((v) => v.status === 'DRAFT');
  const hasDraft = drafts.length > 0;
  const draftId = drafts[0]?.id;
  const isPublished = template.status === 'PUBLISHED';

  if (templateVersions.length === 0) return null;

  if (template.isSystem && isPublished) {
    async function cloneAsMine() {
      setBusy(true);
      setErr(null);
      try {
        const cloneCode = `copy-${Date.now()}`;
        const cloned = await api.core.templates.clone(template.id, { newCode: cloneCode });
        await api.core.templates.update(cloned.id, {
          title: cloned.title,
          authorName: fullName(user) || null,
        }).catch(() => {});
        const newVersion = await api.core.templates.createFrom(
          cloned.id,
          template.currentVersionId,
          { createdBy: fullName(user) || null, changeComment: 'Копия системного шаблона' },
        );
        await onRefetch();
        navigate(`/template-versions/${newVersion.id}`);
      } catch (e) {
        setErr(e.message || 'Ошибка клонирования');
      } finally {
        setBusy(false);
      }
    }
    return (
      <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 2 }}>
        {err && <span style={{ fontSize: 11, color: 'var(--danger-500)' }}>{err}</span>}
        <Button size="sm" tone="primary" icon="copy" onClick={cloneAsMine} disabled={busy}>
          {busy ? 'Копируем…' : 'Скопировать как мой'}
        </Button>
      </div>
    );
  }

  if (hasDraft) {
    return (
      <Button size="sm" tone="primary" icon="wand" onClick={() => navigate(`/template-versions/${draftId}`)}>
        Продолжить редактирование
      </Button>
    );
  }

  if (isPublished && template.currentVersionId) {
    async function createFrom() {
      setBusy(true);
      setErr(null);
      try {
        const newVersion = await api.core.templates.createFrom(
          template.id,
          template.currentVersionId,
          { createdBy: fullName(user) || null, changeComment: 'Новая редакция' },
        );
        await onRefetch();
        navigate(`/template-versions/${newVersion.id}`);
      } catch (e) {
        setErr(e.message || 'Ошибка создания редакции');
      } finally {
        setBusy(false);
      }
    }
    return (
      <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 2 }}>
        {err && <span style={{ fontSize: 11, color: 'var(--danger-500)' }}>{err}</span>}
        <Button size="sm" tone="primary" icon="plus" onClick={createFrom} disabled={busy}>
          {busy ? 'Создаём…' : 'Новая редакция'}
        </Button>
      </div>
    );
  }

  return null;
}

function TemplateCard({ template, allVersions, isArchived, onArchive, onDelete, onRestore, onRefetch, navigate }) {
  const lastPublished = allVersions
    .filter((v) => v.templateId === template.id && v.status === 'PUBLISHED')
    .sort((a, b) => b.number - a.number)[0];

  return (
    <section className={`card template-card hoverable${isArchived ? ' is-archived' : ''}${template.isSystem ? ' is-system' : ''}`}>
      <div className="tc-stripe" />
      <div className="tc-body">
        <h3>{template.title}</h3>
        <p>{template.description || <span className="muted">Без описания</span>}</p>
        <div className="tc-meta">
          <TemplateStatusBadge template={template} allVersions={allVersions} />
          {template.isSystem && <Badge tone="info">Системный</Badge>}
          {template.code && !template.isSystem && !/^copy-\d/.test(template.code) && <Badge tone="muted">{template.code}</Badge>}
        </div>
        <div className="small" style={{ marginTop: 2 }}>
          {lastPublished
            ? `Последняя публикация: ${formatDate(lastPublished.createdAt)}`
            : `Обновлён ${relativeTime(template.updatedAt)}`}
          {template.author ? ` · ${template.author}` : ''}
        </div>
      </div>
      <div className="tc-footer">
        <div style={{ display: 'flex', gap: 4 }}>
          {!template.isSystem && (
            <>
              {isArchived ? (
                <IconButton
                  icon="refresh"
                  tone="ghost"
                  title="Восстановить из архива"
                  onClick={(e) => { e.stopPropagation(); onRestore(template.id); }}
                />
              ) : (
                <IconButton
                  icon="archive"
                  tone="ghost"
                  title="Архивировать"
                  onClick={(e) => { e.stopPropagation(); onArchive(template.id); }}
                />
              )}
              <IconButton
                icon="trash"
                tone="danger-ghost"
                title="Удалить безвозвратно"
                onClick={(e) => { e.stopPropagation(); onDelete(template.id); }}
              />
            </>
          )}
        </div>
        <div style={{ display: 'flex', gap: 6, alignItems: 'center', justifyContent: 'flex-end' }}>
          <Button size="sm" icon="eye" onClick={() => navigate(`/templates/${template.id}`)}>Детали</Button>
          {!isArchived && (
            <TemplateCardAction
              template={template}
              allVersions={allVersions}
              onRefetch={onRefetch}
            />
          )}
        </div>
      </div>
    </section>
  );
}

function TemplateStatusBadge({ template, allVersions }) {
  const templateVersions = allVersions.filter((v) => v.templateId === template.id);
  const drafts = templateVersions.filter((v) => v.status === 'DRAFT');
  const publishedList = templateVersions.filter((v) => v.status === 'PUBLISHED');

  if (templateVersions.length === 0) return null;

  if (publishedList.length > 0 && drafts.length > 0) {
    return <Badge tone="warning">Опубликован · готовится новая редакция</Badge>;
  }

  if (drafts.length > 0 && publishedList.length === 0) {
    return <Badge tone="muted">Ещё не опубликован</Badge>;
  }

  if (publishedList.length > 0) {
    return <Badge tone="success">Готов к использованию</Badge>;
  }
  return null;
}

export function TemplatesPage() {
  const { api } = useAuth();
  const { data, loading, error, refetch } = useCoreData();
  const navigate = useNavigate();
  const [creating, setCreating] = React.useState(false);
  const [busy, setBusy] = React.useState(false);
  const [mutationError, setMutationError] = React.useState(null);
  const [systemCollapsed, setSystemCollapsed] = React.useState(null);
  const hasUserTemplates = React.useMemo(() => data.templates.some((t) => !t.isSystem), [data.templates]);

  const [urlState, setUrlState] = useUrlState({
    tab: 'active',
    q: '',
    sort: 'updated',
  });

  async function archiveTemplate(id) {
    if (!window.confirm('Архивировать шаблон? Его можно будет восстановить.')) return;
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.templates.remove(id);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  async function deleteTemplate(id) {
    if (!window.confirm('Удалить шаблон безвозвратно? Это действие нельзя отменить.')) return;
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.templates.forceDelete(id);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  async function restoreTemplate(id) {
    setBusy(true);
    setMutationError(null);
    try {
      await api.core.templates.restore(id);
      await refetch();
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  async function createTemplate(template) {
    setBusy(true);
    setMutationError(null);
    try {
      const created = await api.core.templates.create({
        code: template.code || slugify(template.title),
        title: template.title,
        description: template.description || null,
        authorName: template.author || null,
      });
      const version = await api.core.templates.createVersion(created.id, {
        createdBy: template.author || null,
        changeComment: 'Исходная версия',
      });
      setCreating(false);
      await refetch();
      navigate(`/template-versions/${version.id}`);
    } catch (err) {
      setMutationError(err);
    } finally {
      setBusy(false);
    }
  }

  const hasDraft = React.useCallback(
    (templateId) => data.versions.some((v) => v.templateId === templateId && v.status === 'DRAFT'),
    [data.versions],
  );

  const counts = React.useMemo(() => {
    const active = data.templates.filter((t) => t.status !== 'ARCHIVED');
    const working = active.filter((t) => hasDraft(t.id));
    const published = active.filter((t) => t.status === 'PUBLISHED' && !hasDraft(t.id));
    const archived = data.templates.filter((t) => t.status === 'ARCHIVED');
    return {
      active: active.length,
      working: working.length,
      published: published.length,
      archived: archived.length,
    };
  }, [data.templates, hasDraft])

  const byTab = React.useMemo(() => {
    const all = data.templates;
    switch (urlState.tab) {
      case 'working':   return all.filter((t) => t.status !== 'ARCHIVED' && hasDraft(t.id));
      case 'published': return all.filter((t) => t.status === 'PUBLISHED' && !hasDraft(t.id));
      case 'archived':  return all.filter((t) => t.status === 'ARCHIVED');
      case 'active':
      default:          return all.filter((t) => t.status !== 'ARCHIVED');
    }
  }, [data.templates, urlState.tab, hasDraft]);

  const bySearch = React.useMemo(() => {
    const q = urlState.q.trim().toLowerCase();
    if (!q) return byTab;
    return byTab.filter((t) =>
      (t.title || '').toLowerCase().includes(q) ||
      (t.code || '').toLowerCase().includes(q)
    );
  }, [byTab, urlState.q]);

  const sorted = React.useMemo(() => {
    const arr = [...bySearch];
    if (urlState.sort === 'alpha') {
      arr.sort((a, b) => (a.title || '').localeCompare(b.title || '', 'ru'));
    } else {
      arr.sort((a, b) => new Date(b.updatedAt) - new Date(a.updatedAt));
    }
    return arr;
  }, [bySearch, urlState.sort]);

  if (loading && data.templates.length === 0) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Шаблоны"
        eyebrowIcon="layers"
        title="Шаблоны ведомостей"
        description="Создавайте и ведите типовые формы для ваших ведомостей"
        actions={<Button tone="primary" icon="plus" onClick={() => setCreating(true)}>Создать шаблон</Button>}
      />

      <ErrorPanel error={error || mutationError} />

      {data.templates.length > 0 && (
        <div className="templates-toolbar">
          <SegmentedControl
            value={urlState.tab}
            onChange={(tab) => setUrlState({ tab })}
            options={[
              { value: 'active',    label: `Активные (${counts.active})` },
              { value: 'working',   label: `В работе (${counts.working})` },
              { value: 'published', label: `Опубликованные (${counts.published})` },
              { value: 'archived',  label: `Архив (${counts.archived})` },
            ]}
          />
          <div className="templates-toolbar-right">
            <SearchBox
              value={urlState.q}
              onChange={(val) => setUrlState({ q: val })}
              placeholder="Поиск по названию или коду"
            />
            <SegmentedControl
              value={urlState.sort}
              onChange={(sort) => setUrlState({ sort })}
              options={[
                { value: 'updated', label: 'По дате' },
                { value: 'alpha', label: 'А–Я' },
              ]}
            />
          </div>
        </div>
      )}

      {data.templates.length === 0 ? (
        <Card>
          <EmptyState
            icon="layers"
            title="Шаблонов ещё нет"
            description="Создайте первый шаблон и откройте конструктор."
            action={<Button tone="primary" icon="plus" onClick={() => setCreating(true)}>Создать шаблон</Button>}
          />
        </Card>
      ) : sorted.length === 0 ? (
        <Card>
          <EmptyState
            icon="search"
            title={emptyTabTitle(urlState.tab, urlState.q)}
            description={emptyTabDescription(urlState.tab, urlState.q)}
          />
        </Card>
      ) : (() => {
        const systemTemplates = sorted.filter((t) => t.isSystem);
        const userTemplates = sorted.filter((t) => !t.isSystem);
        const isSystemCollapsed = systemCollapsed !== null ? systemCollapsed : hasUserTemplates;
        const cardProps = (template) => ({
          key: template.id,
          template,
          allVersions: data.versions,
          isArchived: template.status === 'ARCHIVED',
          onArchive: archiveTemplate,
          onDelete: deleteTemplate,
          onRestore: restoreTemplate,
          onRefetch: refetch,
          navigate,
        });
        return (
          <>
            {systemTemplates.length > 0 && (
              <>
                <div
                  className="section-header"
                  style={{ cursor: 'pointer', userSelect: 'none' }}
                  onClick={() => setSystemCollapsed(!isSystemCollapsed)}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <Icon name={isSystemCollapsed ? 'chevronRight' : 'chevronDown'} size={14} style={{ color: 'var(--text-muted)', flexShrink: 0 }} />
                    <h2 style={{ margin: 0 }}>Системные шаблоны</h2>
                    <span className="muted small" style={{ marginLeft: 4 }}>({systemTemplates.length})</span>
                  </div>
                  <p className="muted small">Нажмите «Скопировать как мой» для редактирования</p>
                </div>
                {!isSystemCollapsed && (
                  <div className="grid auto-340">
                    {systemTemplates.map((t) => <TemplateCard {...cardProps(t)} />)}
                  </div>
                )}
              </>
            )}
            {userTemplates.length > 0 && (
              <>
                {systemTemplates.length > 0 && (
                  <div className="section-header"><h2>Мои шаблоны</h2></div>
                )}
                <div className="grid auto-340">
                  {userTemplates.map((t) => <TemplateCard {...cardProps(t)} />)}
                </div>
              </>
            )}
          </>
        );
      })()}

      {creating && (
        <TemplateCreateModal
          onClose={() => setCreating(false)}
          onSave={createTemplate}
          busy={busy}
        />
      )}
    </div>
  );
}

function slugify(text) {
  return String(text || '')
    .toLowerCase()
    .replace(/[^a-z0-9а-яё]+/gi, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 64) || `template-${Date.now()}`;
}

function TemplateCreateModal({ onClose, onSave, busy }) {
  const { user } = useAuth();
  const form = useForm({
    title: '',
    code: '',
    description: '',
    author: fullName(user),
  });
  return (
    <FormModal
      title="Создать шаблон ведомости"
      description="Название, код и автор шаблона."
      onClose={onClose}
      onSubmit={(event) => { event.preventDefault(); onSave(form.values); }}
      submitIcon="arrowRight"
      submitText={busy ? 'Создаём…' : 'Создать и открыть конструктор'}
    >
      <TextInput label="Название" required {...form.bind('title')} />
      <TextInput label="Код" hint="Латиницей, без пробелов. Оставьте пустым — подберётся автоматически" {...form.bind('code')} />
      <TextInput label="Автор" {...form.bind('author')} />
      <TextArea label="Описание" rows={3} {...form.bind('description')} />
    </FormModal>
  );
}

export function TemplateNewPage() {
  return <TemplatesPage />;
}

export function TemplateDetailsPage() {
  const { templateId } = useParams();
  const { api, user } = useAuth();
  const { data, loading, refetch } = useCoreData();
  const navigate = useNavigate();

  const template = findById(data.templates, templateId);
  const versions = data.versions.filter((v) => v.templateId === template?.id);
  const drafts = versions.filter((v) => v.status === 'DRAFT');
  const publishedVersions = versions
    .filter((v) => v.status === 'PUBLISHED')
    .sort((a, b) => b.number - a.number);
  const currentPublished = publishedVersions[0] || null;

  const [historyOpen, setHistoryOpen] = React.useState(false);
  const [creatingFrom, setCreatingFrom] = React.useState(false);
  const [createErr, setCreateErr] = React.useState(null);
  const [cloningSystem, setCloningSystem] = React.useState(false);
  const [cloneErr, setCloneErr] = React.useState(null);

  async function createNewRevision(sourceVersionId) {
    setCreatingFrom(true);
    setCreateErr(null);
    try {
      const newVersion = await api.core.templates.createFrom(
        template.id,
        sourceVersionId,
        { createdBy: fullName(user) || null, changeComment: 'Новая редакция' },
      );
      await refetch();
      navigate(`/template-versions/${newVersion.id}`);
    } catch (e) {
      setCreateErr(e.message || 'Ошибка создания редакции');
    } finally {
      setCreatingFrom(false);
    }
  }

  async function cloneSystemTemplate() {
    setCloningSystem(true);
    setCloneErr(null);
    try {
      const cloneCode = `copy-${Date.now()}`;
      const cloned = await api.core.templates.clone(template.id, { newCode: cloneCode });
      const newVersion = await api.core.templates.createFrom(
        cloned.id,
        template.currentVersionId,
        { createdBy: fullName(user) || null, changeComment: 'Копия системного шаблона' },
      );
      await refetch();
      navigate(`/template-versions/${newVersion.id}`);
    } catch (e) {
      setCloneErr(e.message || 'Ошибка клонирования');
    } finally {
      setCloningSystem(false);
    }
  }

  if (loading && !template) {
    return <div className="page-container"><LoadingState /></div>;
  }

  if (!template) {
    return (
      <div className="page-container">
        <Card>
          <EmptyState
            icon="layers"
            title="Шаблон не найден"
            description="Возможно, он был удалён."
            action={<ButtonLink to="/templates" tone="primary" icon="arrowLeft">К списку шаблонов</ButtonLink>}
          />
        </Card>
      </div>
    );
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Шаблон"
        eyebrowIcon="layers"
        title={template.title}
        description={template.description}
        actions={<ButtonLink to="/templates" icon="arrowLeft">К списку</ButtonLink>}
      />

      <div className="grid cols-3">
        <Card>
          <CardBody>
            <div className="small" style={{ fontWeight: 700 }}>Статус</div>
            <div style={{ marginTop: 6 }}><Badge value={template.status} dot /></div>
          </CardBody>
        </Card>
        <Card>
          <CardBody>
            <div className="small" style={{ fontWeight: 700 }}>Автор</div>
            <div style={{ marginTop: 6, fontWeight: 600 }}>{template.author || '—'}</div>
          </CardBody>
        </Card>
        <Card>
          <CardBody>
            <div className="small" style={{ fontWeight: 700 }}>Актуальная редакция</div>
            <div style={{ marginTop: 6, fontWeight: 600, fontSize: 13 }}>
              {currentPublished
                ? versionLabel(currentPublished)
                : (drafts[0] ? `${versionLabel(drafts[0])} (черновик)` : '—')}
            </div>
          </CardBody>
        </Card>
      </div>

      <Card>
        <CardHeader
          icon="check"
          title="Актуальная версия"
          description={currentPublished
            ? `Опубликована ${formatDate(currentPublished.createdAt)}`
            : 'Черновик — ещё не опубликована'}
        />
        <CardBody>
          {currentPublished ? (
            <div style={{ display: 'flex', alignItems: 'flex-start', gap: 16, flexWrap: 'wrap' }}>
              <div style={{ flex: 1 }}>
                <div style={{ fontWeight: 600 }}>{versionLabel(currentPublished)}</div>
                {currentPublished.changeComment && (
                  <div className="small muted" style={{ marginTop: 2 }}>{currentPublished.changeComment}</div>
                )}
              </div>
              <div style={{ display: 'flex', gap: 8, flexShrink: 0, flexWrap: 'wrap', alignItems: 'center' }}>
                <ButtonLink
                  size="sm"
                  icon={template.isSystem ? 'eye' : 'edit'}
                  tone={template.isSystem ? 'secondary' : 'primary'}
                  to={`/template-versions/${currentPublished.id}`}
                >
                  {template.isSystem ? 'Просмотреть' : 'Обновить содержимое'}
                </ButtonLink>
                {drafts.length === 0 ? (
                  <>
                    {(createErr || cloneErr) && (
                      <span style={{ fontSize: 11, color: 'var(--danger-500)' }}>{createErr || cloneErr}</span>
                    )}
                    {template.isSystem ? (
                      <Button
                        size="sm"
                        tone="primary"
                        icon="copy"
                        onClick={cloneSystemTemplate}
                        disabled={cloningSystem}
                      >
                        {cloningSystem ? 'Копируем…' : 'Скопировать как мой'}
                      </Button>
                    ) : (
                      <Button
                        size="sm"
                        tone="secondary"
                        icon="plus"
                        onClick={() => createNewRevision(currentPublished.id)}
                        disabled={creatingFrom}
                      >
                        {creatingFrom ? 'Создаём…' : 'Новая редакция для структуры'}
                      </Button>
                    )}
                  </>
                ) : (
                  <ButtonLink size="sm" tone="primary" icon="wand" to={`/template-versions/${drafts[0].id}`}>
                    Продолжить редактирование
                  </ButtonLink>
                )}
              </div>
            </div>
          ) : drafts[0] ? (
            <div style={{ display: 'flex', alignItems: 'center', gap: 16, flexWrap: 'wrap' }}>
              <div style={{ flex: 1 }}>
                <div style={{ fontWeight: 600 }}>{versionLabel(drafts[0])}</div>
                <div className="small muted">Черновик — не опубликована</div>
              </div>
              <ButtonLink size="sm" tone="primary" icon="wand" to={`/template-versions/${drafts[0].id}`}>
                Продолжить редактирование
              </ButtonLink>
            </div>
          ) : (
            <div className="muted small">Нет версий. Создайте первый шаблон.</div>
          )}
        </CardBody>
      </Card>

      {drafts.length > 0 && (
        <Card>
          <CardHeader icon="edit" title="Черновики" description={`В работе: ${drafts.length}`} />
          <Table headers={['Редакция', 'Автор', 'На основе', { label: 'Действия', align: 'right' }]}>
            {drafts.map((version) => {
              const parentVer = version.parentVersionId
                ? versions.find((v) => v.id === version.parentVersionId)
                : null;
              return (
                <tr key={version.id}>
                  <td>
                    <div style={{ fontWeight: 600 }}>{versionLabel(version)}</div>
                    {version.changeComment && (
                      <div className="small muted">{version.changeComment}</div>
                    )}
                  </td>
                  <td>{version.createdBy || '—'}</td>
                  <td className="small muted">
                    {parentVer ? versionLabel(parentVer) : '—'}
                  </td>
                  <td className="td-actions">
                    <RowActions>
                      <ButtonLink size="sm" tone="primary" icon="wand" to={`/template-versions/${version.id}`}>
                        Открыть конструктор
                      </ButtonLink>
                    </RowActions>
                  </td>
                </tr>
              );
            })}
          </Table>
        </Card>
      )}

      {publishedVersions.length > 0 && (
        <Card>
          <CardHeader
            icon="clock"
            title="История публикаций"
            description={`${publishedVersions.length} опубликованных редакций`}
          />
          <CardBody>
            <Button
              size="sm"
              tone="ghost"
              onClick={() => setHistoryOpen((v) => !v)}
            >
              {historyOpen ? 'Свернуть историю' : 'Показать историю'}
            </Button>
          </CardBody>
          {historyOpen && (
            <Table headers={['Редакция', 'Автор', 'Комментарий', { label: 'Действия', align: 'right' }]}>
              {publishedVersions.map((version) => (
                <tr key={version.id}>
                  <td>
                    <div style={{ fontWeight: 600 }}>{versionLabel(version)}</div>
                    <div className="small muted">Опубликована {formatDate(version.createdAt)}</div>
                  </td>
                  <td>{version.createdBy || '—'}</td>
                  <td>{version.changeComment || '—'}</td>
                  <td className="td-actions">
                    <RowActions>
                      <ButtonLink size="sm" icon="eye" to={`/template-versions/${version.id}`}>
                        Просмотреть
                      </ButtonLink>
                    </RowActions>
                  </td>
                </tr>
              ))}
            </Table>
          )}
        </Card>
      )}
    </div>
  );
}
