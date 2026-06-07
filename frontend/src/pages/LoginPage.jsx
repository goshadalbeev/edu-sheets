import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../app/AuthProvider';
import { useForm } from '../shared/store';
import { Button, SegmentedControl, TextInput } from '../shared/ui';

export function LoginPage() {
  const { login, register, addToast } = useAuth();
  const navigate = useNavigate();
  const [mode, setMode] = React.useState('login');
  const [submitting, setSubmitting] = React.useState(false);
  const form = useForm({
    email: '',
    password: '',
    firstName: '',
    lastName: '',
  });

  async function submit(event) {
    event.preventDefault();
    setSubmitting(true);
    try {
      if (mode === 'register') await register(form.values);
      else await login(form.values);
      navigate('/', { replace: true });
    } catch (error) {
      addToast({ tone: 'danger', title: error.message || 'Не удалось выполнить запрос' });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="auth-page">
      <div className="auth-hero">
        <div className="brand">
          <div className="brand-mark">ES</div>
          <div className="brand-text">
            <strong>EduSheets</strong>
            <span>Конструктор ведомостей</span>
          </div>
        </div>

        <div>
          <h1>
            Конструируйте ведомости и экспортируйте в <em>любую</em> табличную систему.
          </h1>
          <p style={{ marginTop: 16 }}>
            Опишите дисциплину, подключите учебные группы, настройте шаблон с листами и правилами ячеек — система
            автоматически соберёт готовую ведомость и выгрузит её в Google Sheets, Excel или другую систему.
          </p>
        </div>

      </div>

      <div className="auth-form-wrap">
        <div className="auth-card">
          <h2>Добро пожаловать</h2>
          <p>Войдите в аккаунт или зарегистрируйте нового пользователя.</p>

          <SegmentedControl
            value={mode}
            onChange={setMode}
            options={[
              { value: 'login', label: 'Вход' },
              { value: 'register', label: 'Регистрация' },
            ]}
          />

          <form onSubmit={submit}>
            {mode === 'register' && (
              <div className="form-grid cols-2">
                <TextInput label="Имя" required {...form.bind('firstName')} />
                <TextInput label="Фамилия" required {...form.bind('lastName')} />
              </div>
            )}
            <TextInput label="Email" type="email" required {...form.bind('email')} />
            <TextInput label="Пароль" type="password" required {...form.bind('password')} />

            <Button type="submit" tone="primary" size="lg" className="full" iconAfter="arrowRight" disabled={submitting}>
              {submitting ? 'Подождите…' : mode === 'register' ? 'Создать аккаунт' : 'Войти'}
            </Button>
          </form>
        </div>
      </div>
    </div>
  );
}
