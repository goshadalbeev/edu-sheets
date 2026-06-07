import React from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useCoreData, useForm, findById } from '../shared/store';
import { fullName, label } from '../shared/constants';
import {
  Alert, Badge, Button, ButtonLink, Card, CardBody, CardHeader, Checkbox,
  EmptyState, ErrorPanel, LoadingState, PageHeader, SelectInput,
  Stepper, TextInput,
} from '../shared/ui';
import { Icon } from '../shared/icons';
import { EnumOptions, options as _opts } from './_shared';

const options = _opts;

const STEPS = [
  { label: 'Контекст', hint: 'Дисциплина и шаблон' },
  { label: 'Параметры', hint: 'Название и система' },
  { label: 'Готово', hint: 'Проверка и запуск' },
];

function GoogleOAuthSection({ onStatusChange }) {
  const { api } = useAuth();
  const [status, setStatus] = React.useState({ configured: true, connected: false, email: null });
  const [loading, setLoading] = React.useState(true);
  const [connecting, setConnecting] = React.useState(false);
  const [oauthError, setOauthError] = React.useState(null);

  const checkStatus = React.useCallback(async () => {
    try {
      const s = await api.auth.google.getStatus();
      setStatus(s);
      onStatusChange?.(s);
      return s;
    } catch {
      return null;
    }
  }, [api, onStatusChange]);

  React.useEffect(() => {
    checkStatus().finally(() => setLoading(false));
  }, [checkStatus]);

  React.useEffect(() => {
    function handleMessage(e) {
      if (e.data?.type === 'GOOGLE_OAUTH_SUCCESS') {
        setConnecting(false);
        checkStatus();
      }
    }
    window.addEventListener('message', handleMessage);
    return () => window.removeEventListener('message', handleMessage);
  }, [checkStatus]);

  async function connect() {
    setOauthError(null);
    try {
      const result = await api.auth.google.getUrl();
      if (!result.configured || !result.url) {
        setOauthError(new Error(
          'Google OAuth не настроен на сервере. ' +
          'Укажите GOOGLE_CLIENT_ID и GOOGLE_CLIENT_SECRET.',
        ));
        return;
      }
      setConnecting(true);
      const popup = window.open(
        result.url,
        'google-oauth',
        'width=520,height=640,left=200,top=100',
      );
      if (!popup) {
        setOauthError(new Error(
          'Браузер заблокировал всплывающее окно. ' +
          'Разрешите попапы для этого сайта и повторите.',
        ));
        setConnecting(false);
        return;
      }
      const poll = setInterval(async () => {
        if (popup.closed) {
          clearInterval(poll);
          setConnecting(false);
          await checkStatus();
        }
      }, 600);
    } catch (err) {
      setOauthError(err);
      setConnecting(false);
    }
  }

  async function disconnect() {
    setOauthError(null);
    try {
      await api.auth.google.disconnect();
      const next = { ...status, connected: false, email: null };
      setStatus(next);
      onStatusChange?.(next);
    } catch (err) {
      setOauthError(err);
    }
  }

  if (loading) {
    return (
      <div style={{
        padding: '12px 14px', borderRadius: 8,
        border: '1px solid var(--border)',
        background: 'var(--surface-muted, #f8fafc)',
        color: 'var(--text-muted)', fontSize: 13,
      }}>
        Проверка подключения Google…
      </div>
    );
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>

      {!status.configured && (
        <Alert tone="warning" className="dense" title="Google OAuth не настроен">
          <p>
            Укажите <code>GOOGLE_CLIENT_ID</code> и <code>GOOGLE_CLIENT_SECRET</code>{' '}
            в конфигурации сервера (application.yaml или переменные окружения).
          </p>
        </Alert>
      )}

      {status.configured && status.connected && (
        <div style={{
          padding: '12px 14px', borderRadius: 8,
          border: '1px solid #bbf7d0', background: '#f0fdf4',
          display: 'flex', alignItems: 'center', gap: 10,
        }}>
          <div style={{ flex: 1, fontSize: 13 }}>
            <div style={{ fontWeight: 600, color: '#15803d' }}>Google аккаунт подключён</div>
            {status.email && (
              <div style={{ color: 'var(--text-muted)', marginTop: 2 }}>{status.email}</div>
            )}
            <div style={{ color: 'var(--text-muted)', marginTop: 2 }}>
              Все таблицы будут создаваться в Drive этого аккаунта.
            </div>
          </div>
          <Button size="sm" tone="ghost" onClick={disconnect}>Отключить</Button>
        </div>
      )}

      {status.configured && status.connected && (
        <div style={{
          marginTop: 8, padding: '10px 14px', borderRadius: 8,
          border: '1px solid #fde68a', background: '#fffbeb',
          fontSize: 12, color: '#92400e',
          display: 'flex', alignItems: 'flex-start', gap: 8,
        }}>
          <span style={{ marginTop: 1 }}>⚠️</span>
          <span>
            Для защиты ячеек от редактирования включите{' '}
            <a
              href="https://script.google.com/home/usersettings"
              target="_blank"
              rel="noopener noreferrer"
              style={{ color: '#b45309', fontWeight: 600 }}
            >
              Apps Script API
            </a>
            {' '}в настройках Google аккаунта (один раз).
          </span>
        </div>
      )}

      {status.configured && !status.connected && (
        <div style={{
          padding: '14px', borderRadius: 8,
          border: '1px solid var(--brand-200, #bfdbfe)',
          background: 'var(--brand-50, #eff6ff)',
        }}>
          <div style={{ fontSize: 13, color: 'var(--text-muted)', marginBottom: 10 }}>
            Для экспорта в Google Sheets необходимо авторизовать аккаунт Google.
            Откроется окно подтверждения доступа.
          </div>
          <Button tone="primary" onClick={connect} disabled={connecting}>
            {connecting ? 'Ожидание подтверждения…' : 'Подключить аккаунт Google'}
          </Button>
        </div>
      )}

      {oauthError && (
        <Alert tone="warning" className="dense" title="Ошибка подключения">
          <p>{oauthError.message}</p>
        </Alert>
      )}
    </div>
  );
}

export function StatementGenerationPage() {
  const { api, user } = useAuth();
  const { data, loading, error } = useCoreData();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const presetOfferingId = searchParams.get('offeringId') || '';
  const [step, setStep] = React.useState(0);
  const [busy, setBusy] = React.useState(false);
  const [submitError, setSubmitError] = React.useState(null);
  const [googleStatus, setGoogleStatus] = React.useState({ configured: true, connected: false, email: null });

  const form = useForm({
    offeringId: presetOfferingId,
    templateId: '',
    versionId: '',
    providerType: '',
    title: '',
    startExport: true,
  });

  React.useEffect(() => {
    if (!presetOfferingId) return;
    if (loading) return;
    if (!data.offerings.find((o) => String(o.id) === String(presetOfferingId))) {
      form.update('offeringId', '');
    }
  }, [presetOfferingId, loading, data.offerings]);

  React.useEffect(() => {
    if (!form.values.templateId) return;
    const tmpl = findById(data.templates, form.values.templateId);
    if (tmpl?.currentVersionId) {
      if (String(form.values.versionId) !== String(tmpl.currentVersionId)) {
        form.update('versionId', tmpl.currentVersionId);
      }
    } else {
      form.update('versionId', '');
    }
  }, [form.values.templateId, data.templates]);

  React.useEffect(() => {
    if (!form.values.offeringId) return;
    if (!form.values.templateId) return;
    const currentOffering = findById(data.offerings, form.values.offeringId);
    const examType = currentOffering?.examType ?? null;
    if (!examType) return;
    const tmpl = findById(data.templates, form.values.templateId);
    if (!tmpl) return;
    const hasMatch = (data.versions || [])
      .filter((v) => v.templateId === tmpl.id)
      .some((v) => v.finalControlType === examType);
    if (!hasMatch) {
      form.update('templateId', '');
      form.update('versionId', '');
    }
  }, [form.values.offeringId]);

  const offering = findById(data.offerings, form.values.offeringId);
  const template = findById(data.templates, form.values.templateId);
  const version = findById(data.versions, form.values.versionId);

  const requiredExamType = offering?.examType ?? null;

  const versionsByTemplate = React.useMemo(() => {
    const map = {};
    data.versions.forEach((v) => {
      if (!map[v.templateId]) map[v.templateId] = [];
      map[v.templateId].push(v);
    });
    return map;
  }, [data.versions]);

  const eligibleTemplates = React.useMemo(() => {
    if (!requiredExamType) return data.templates;
    return data.templates.filter((t) =>
      (versionsByTemplate[t.id] || []).some((v) => v.finalControlType === requiredExamType)
    );
  }, [data.templates, versionsByTemplate, requiredExamType]);

  const templateVersions = template
    ? data.versions.filter((v) => v.templateId === template.id)
    : [];
  const templateDrafts = templateVersions.filter((v) => v.status === 'DRAFT');
  const templatePublished = templateVersions.filter((v) => v.status === 'PUBLISHED');
  const selectableVersions = template?.currentVersionId
    ? templateVersions.filter((v) => v.status === 'PUBLISHED' && (requiredExamType == null || v.finalControlType === requiredExamType))
    : templateVersions.filter((v) => requiredExamType == null || v.finalControlType === requiredExamType);
  const hasMultipleDrafts = templateDrafts.length > 1;
  const hasDraftAlongPublished = templateDrafts.length > 0 && templatePublished.length > 0;
  const students = [...new Set((offering?.groupIds || []).flatMap((gid) => findById(data.groups, gid)?.studentIds || []))]
    .map((id) => findById(data.students, id))
    .filter(Boolean);
  const activeStudents = students.filter((s) => s.status !== false);

  const googleConnected = form.values.providerType !== 'GOOGLE_SHEETS' || googleStatus.connected;

  const readiness = [
    { key: 'teacher', title: 'Преподаватель', sub: fullName(user), ok: !!user, warn: false },
    { key: 'offering', title: 'Дисциплина выбрана', sub: offering ? offering.title : 'Не выбрана', ok: !!offering, warn: false },
    {
      key: 'groups',
      title: 'Группы дисциплины',
      sub: offering ? `${offering.groupIds.length} групп` : '—',
      ok: (offering?.groupIds || []).length > 0,
      warn: false,
    },
    {
      key: 'students',
      title: 'Студенты',
      sub: `${activeStudents.length} активных из ${students.length}`,
      compactSub: `${activeStudents.length} / ${students.length}`,
      ok: activeStudents.length > 0,
      warn: students.length > 0 && activeStudents.length === 0,
    },
    {
      key: 'template',
      title: 'Шаблон',
      sub: template ? `${template.title} · ${label(template.status)}` : 'Не выбран',
      ok: !!template && !!template.currentVersionId,
      warn: !!template && !template.currentVersionId,
    },
    {
      key: 'version',
      title: 'Редакция',
      sub: version ? `${label(version.status)} · v${version.number}` : 'Не выбрана',
      compactSub: version ? `v${version.number}` : 'Не выбрана',
      ok: !!version && version.status === 'PUBLISHED',
      warn: !!(version && version.status !== 'PUBLISHED'),
    },
    {
      key: 'provider',
      title: 'Табличная система',
      sub: form.values.providerType
        ? `${label(form.values.providerType, 'providerType')}${
            form.values.providerType === 'GOOGLE_SHEETS'
              ? googleStatus.connected
                ? ` · ${googleStatus.email || 'подключено'}`
                : ' · не подключено'
              : ''
          }`
        : 'Не выбрано',
      ok: !!form.values.providerType && googleConnected,
      warn: !!form.values.providerType && !googleConnected,
    },
  ];
  const allReady = readiness.every((r) => r.ok);

  function canAdvance() {
    if (step === 0) {
      const examOk = requiredExamType === null
        ? (!!version && version.status === 'PUBLISHED')
        : (!!version && version.finalControlType === requiredExamType);
      return !!form.values.offeringId && !!form.values.versionId && examOk;
    }
    if (step === 1) return !!form.values.providerType && googleConnected;
    return true;
  }

  async function submit() {
    if (!version) {
      setSubmitError(new Error('Сначала выберите версию шаблона'));
      return;
    }
    setBusy(true);
    setSubmitError(null);
    try {
      const created = await api.core.statements.generate({
        templateVersionId: Number(form.values.versionId),
        disciplineOfferingId: Number(form.values.offeringId),
        mode: form.values.startExport ? 'EXPORT' : 'PREVIEW',
        title: form.values.title || null,
        createdBy: fullName(user) || null,
      });
      if (form.values.startExport) {
        try {
          await api.core.statements.export(created.id, {
            statementInstanceId: created.id,
            providerType: form.values.providerType,
            requestedBy: fullName(user) || null,
          });
        } catch (exportError) {
          console.warn('Export trigger failed', exportError);
        }
      }
      navigate(`/statements/${created.id}`);
    } catch (err) {
      if (err?.code === 'OFFERING_EMPTY' || err?.code === 'TEMPLATE_NOT_PUBLISHED') {
        setStep(0);
      }
      setSubmitError(err);
    } finally {
      setBusy(false);
    }
  }

  if (loading && data.offerings.length === 0 && data.templates.length === 0) {
    return <div className="page-container"><LoadingState /></div>;
  }

  return (
    <div className="page-container">
      <PageHeader
        eyebrow="Генерация"
        eyebrowIcon="wand"
        title="Сборка ведомости"
        description="Три шага: выбрать контекст, указать параметры и запустить сборку."
      />

      <ErrorPanel error={error || submitError} />

      <div className="stepper-bar">
        <Stepper steps={STEPS} currentIndex={step} />
      </div>

      <div className="statement-layout">
        <Card className="accent-gen">
          {step === 0 && (
            <>
              <CardHeader icon="book" title="Контекст ведомости" description="Выберите дисциплину, шаблон и редакцию" />
              <CardBody className="spacious step-context">
                {data.offerings.length === 0 ? (
                  <EmptyState
                    icon="book"
                    title="Нет дисциплин"
                    description="Сначала создайте дисциплину в разделе «Дисциплины»."
                    action={<ButtonLink to="/academic/offerings" tone="primary" icon="plus">Создать дисциплину</ButtonLink>}
                  />
                ) : (
                  <div className="form-grid">
                    <SelectInput label="Дисциплина" required {...form.bind('offeringId')}>
                      <option value="">Не выбрано</option>
                      {data.offerings.map((item) => (
                        <option key={item.id} value={item.id}>{item.title} · {item.academicYear}</option>
                      ))}
                    </SelectInput>
                    {offering && (
                      <div className="context-panel">
                        <div className="cp-head">
                          <Icon name="info" size={16} />
                          Контекст дисциплины
                        </div>
                        <div className="cp-grid">
                          <div className="cp-item"><span className="cp-key">Семестр</span><span className="cp-value">{label(offering.semester, 'semester')}</span></div>
                          <div className="cp-item"><span className="cp-key">Год</span><span className="cp-value">{offering.academicYear}</span></div>
                          <div className="cp-item"><span className="cp-key">Аттестация</span><span className="cp-value">{label(offering.examType, 'examType')}</span></div>
                        </div>
                        <div className="cp-groups">
                          <span className="cp-key">Группы</span>
                          <span className="cp-value">{offering.groupIds.map((id) => findById(data.groups, id)?.code).filter(Boolean).join(', ') || '—'}</span>
                        </div>
                      </div>
                    )}
                    <SelectInput
                      label="Шаблон"
                      required
                      disabled={!offering}
                      hint={
                        !offering
                          ? 'Сначала выберите дисциплину'
                          : requiredExamType
                          ? `Показаны шаблоны для «${label(requiredExamType, 'examType')}»`
                          : 'Определяет листы, столбцы и правила ячеек'
                      }
                      {...form.bind('templateId')}
                    >
                      <option value="">Не выбрано</option>
                      {eligibleTemplates.map((item) => (
                        <option key={item.id} value={item.id} disabled={!item.currentVersionId}>
                          {item.title} · {label(item.status)}{!item.currentVersionId ? ' (нет опубл. редакции)' : ''}
                        </option>
                      ))}
                    </SelectInput>
                    <SelectInput
                      label="Редакция шаблона"
                      required
                      disabled={!template}
                      hint={!template ? 'Сначала выберите шаблон' : undefined}
                      {...form.bind('versionId')}
                    >
                      <option value="">Не выбрано</option>
                      {selectableVersions.map((v) => {
                        const date = v.createdAt
                          ? new Date(v.createdAt).toLocaleDateString('ru-RU', { day: 'numeric', month: 'long', year: 'numeric' })
                          : `v${v.number}`;
                        const author = v.createdBy ? ` · ${v.createdBy}` : '';
                        return (
                          <option key={v.id} value={v.id}>Редакция от {date}{author}</option>
                        );
                      })}
                    </SelectInput>
                    {version && version.status !== 'PUBLISHED' ? (
                      <Alert tone="warning" className="dense" title="Редакция не опубликована">
                        <p>Для генерации нужна опубликованная редакция.{' '}
                          <ButtonLink size="sm" tone="outline-brand" icon="wand" to={`/template-versions/${version.id}`}>К конструктору</ButtonLink>
                        </p>
                      </Alert>
                    ) : hasMultipleDrafts && !templatePublished.length ? (
                      <Alert tone="warning" className="dense" title="Несколько черновиков">
                        <p>Для генерации нужна опубликованная версия шаблона.</p>
                      </Alert>
                    ) : hasDraftAlongPublished ? (
                      <Alert tone="info" className="dense" title="Есть черновики">
                        <p>Для генерации используется только опубликованная редакция.</p>
                      </Alert>
                    ) : offering && requiredExamType && eligibleTemplates.length === 0 ? (
                      <Alert tone="warning" className="dense" title="Нет шаблонов для этого типа аттестации">
                        <p>{`Нет опубликованных шаблонов для «${label(requiredExamType, 'examType')}».`}{' '}
                          <ButtonLink size="sm" tone="outline-brand" icon="plus" to="/templates">К шаблонам</ButtonLink>
                        </p>
                      </Alert>
                    ) : offering && !requiredExamType ? (
                      <Alert tone="info" className="dense" title="Аттестация не указана — показаны все шаблоны">
                        <p>Форма аттестации не задана. Доступны все опубликованные шаблоны.</p>
                      </Alert>
                    ) : null}
                  </div>
                )}
              </CardBody>
            </>
          )}

          {step === 1 && (
            <>
              <CardHeader
                icon="settings"
                title="Параметры сборки"
                description="Название ведомости, система экспорта и подключение аккаунта."
              />
              <CardBody className="spacious step-context">
                <div className="form-grid">
                  <TextInput
                    label="Название ведомости"
                    hint="Оставьте пустым — будет составлено автоматически"
                    placeholder={offering ? `${offering.title} · ${new Date().getFullYear()}` : ''}
                    {...form.bind('title')}
                  />

                  <SelectInput
                    label="Табличная система"
                    required
                    hint="Выберите систему для экспорта ведомости"
                    {...form.bind('providerType')}
                  >
                    <option value="">Не выбрано</option>
                    {options.providers.map((p) => (
                      <option key={p} value={p}>{label(p, 'providerType')}</option>
                    ))}
                  </SelectInput>

                  {form.values.providerType === 'GOOGLE_SHEETS' && (
                    <GoogleOAuthSection onStatusChange={setGoogleStatus} />
                  )}

                  <Checkbox
                    label="Сразу запустить экспорт"
                    checked={form.values.startExport}
                    onChange={(value) => form.update('startExport', value)}
                    hint="Иначе ведомость останется в статусе «Собрано» и экспорт можно будет запустить позже"
                  />
                </div>
              </CardBody>
            </>
          )}

          {step === 2 && (
            <>
              <CardHeader icon="checkCircle" title="Готовность" description="Проверьте параметры и запустите генерацию." />
              <CardBody className="spacious step-context">
                {allReady ? (
                  <Alert tone="success" title="Все проверки пройдены">
                    <p>Будет создана ведомость «{form.values.title || `${offering?.title} · ${new Date().getFullYear()}`}» и {form.values.startExport ? 'сразу экспортирована' : 'оставлена в статусе «Собрано»'}.</p>
                  </Alert>
                ) : (
                  <Alert tone="warning" title="Есть предупреждения">
                    <p>Некоторые пункты не отмечены зелёным — при необходимости вернитесь назад и поправьте.</p>
                  </Alert>
                )}
                <div style={{ marginTop: 14 }} className="readiness-list compact">
                  {readiness.map((r) => (
                    <div key={r.key} className={`readiness-row ${r.ok ? 'ok' : r.warn ? 'warn' : ''}`}>
                      <span className="rr-mark">
                        <Icon name={r.ok ? 'check' : 'warning'} size={12} />
                      </span>
                      <div>
                        <div className="rr-title">{r.title}</div>
                        <div className="rr-sub">{r.sub}</div>
                      </div>
                      <Badge tone={r.ok ? 'success' : r.warn ? 'warning' : 'muted'}>
                        {r.ok ? 'готово' : r.warn ? 'внимание' : 'нет'}
                      </Badge>
                    </div>
                  ))}
                </div>
              </CardBody>
            </>
          )}

          <div className="card-footer between">
            <Button onClick={() => setStep((s) => Math.max(0, s - 1))} icon="arrowLeft" disabled={step === 0}>
              Назад
            </Button>
            {step < STEPS.length - 1 ? (
              <Button tone="primary" iconAfter="arrowRight" disabled={!canAdvance()} onClick={() => setStep((s) => s + 1)}>
                Далее
              </Button>
            ) : (
              <Button
                tone="primary"
                icon="play"
                onClick={submit}
                disabled={busy || !allReady}
              >
                {busy ? 'Запуск…' : (form.values.startExport ? 'Собрать и экспортировать' : 'Собрать ведомость')}
              </Button>
            )}
          </div>
        </Card>

        <Card>
          <CardHeader icon="info" title="Сводка" description="Текущее состояние контекста сборки" />
          <CardBody>
            <div className="readiness-list compact">
              {readiness.map((r) => (
                <div key={r.key} className={`readiness-row ${r.ok ? 'ok' : r.warn ? 'warn' : ''}`}>
                  <span className="rr-mark">
                    <Icon name={r.ok ? 'check' : 'warning'} size={12} />
                  </span>
                  <div>
                    <div className="rr-title">{r.title}</div>
                    <div className="rr-sub">{r.compactSub ?? r.sub}</div>
                  </div>
                </div>
              ))}
            </div>
          </CardBody>
        </Card>
      </div>
    </div>
  );
}
