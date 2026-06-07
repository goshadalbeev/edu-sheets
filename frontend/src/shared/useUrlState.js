import React from 'react';
import { useLocation, useNavigate } from 'react-router-dom';

export function useUrlState(defaults) {
  const location = useLocation();
  const navigate = useNavigate();

  const parse = React.useCallback(
    (search) => {
      const params = new URLSearchParams(search);
      const result = { ...defaults };
      for (const [key, def] of Object.entries(defaults)) {
        if (!params.has(key)) continue;
        const raw = params.get(key);
        if (typeof def === 'number') {
          const n = Number(raw);
          if (!Number.isNaN(n)) result[key] = n;
        } else if (typeof def === 'boolean') {
          result[key] = raw === 'true';
        } else if (def === null) {
          result[key] = raw === '' ? null : raw;
        } else {
          result[key] = raw;
        }
      }
      return result;
    },
    [],
  );

  const state = React.useMemo(
    () => parse(location.search),
    [location.search, parse],
  );

  const setState = React.useCallback(
    (updater) => {
      const current = parse(location.search);
      const next = typeof updater === 'function' ? updater(current) : { ...current, ...updater };

      const params = new URLSearchParams();
      for (const [key, value] of Object.entries(next)) {
        if (value !== null && value !== undefined && value !== '' && value !== defaults[key]) {
          params.set(key, String(value));
        }
      }
      const qs = params.toString();
      navigate(
        { pathname: location.pathname, search: qs ? `?${qs}` : '' },
        { replace: true },
      );
    },
    [location.pathname, location.search, navigate, parse, defaults],
  );

  return [state, setState];
}
