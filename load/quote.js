// T017 · NFR-VIA-001 · HU-38: p95 < 300 ms con 500 usuarios durante 5 minutos sobre la cotización.
// Uso: k6 run -e BASE_URL=http://localhost:8080 -e PACKAGE_ID=1 load/quote.js
import http from 'k6/http';
import encoding from 'k6/encoding';
import { check } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const PACKAGE_ID = __ENV.PACKAGE_ID || '1';
const AUTH = 'Basic ' + encoding.b64encode(`${__ENV.USER || 'asesor'}:${__ENV.PASSWORD || 'viajes2026'}`);

export const options = {
  scenarios: {
    cotizacion: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '30s', target: 500 },
        { duration: '5m', target: 500 },
        { duration: '15s', target: 0 },
      ],
    },
  },
  thresholds: {
    'http_req_duration{endpoint:quote}': ['p(95)<300'],
    http_req_failed: ['rate<0.01'],
  },
};

export default function () {
  const travelers = 1 + Math.floor(Math.random() * 6);
  const res = http.get(`${BASE}/api/v1/packages/${PACKAGE_ID}/quote?travelers=${travelers}`, {
    headers: { Authorization: AUTH },
    tags: { endpoint: 'quote' },
  });
  check(res, { 'status 200': (r) => r.status === 200 });
}
