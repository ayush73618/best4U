export const environment = {
  production: true,
  // Same-origin reverse proxy (e.g. nginx) forwards /api to the backend.
  apiBaseUrl: '/api',
  // Origin only, no /api. Empty = same origin as the site.
  serverOrigin: '',
};
