import http from 'k6/http';
import { check, sleep } from 'k6';

/********************
 Scenarios
 - smoke: quick sanity
 - load: sustained normal traffic
 - stress: ramp to high RPS
 - spike: sudden traffic jump
 - soak: long steady moderate load
 - breakpoint: increase until failure
*********************/

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const SCENARIO = (__ENV.SCENARIO || 'smoke').toLowerCase();

const DUR_SHORT = __ENV.DUR_SHORT || '1m';
const DUR_MED = __ENV.DUR_MED || '5m';
const DUR_LONG = __ENV.DUR_LONG || '30m';

const VUS_LOW = Number(__ENV.VUS_LOW || 5);
const VUS_MED = Number(__ENV.VUS_MED || 20);
const VUS_HIGH = Number(__ENV.VUS_HIGH || 100);

export const options = (() => {
  switch (SCENARIO) {
    case 'smoke':
      return { vus: VUS_LOW, duration: '30s', thresholds: baseThresholds() };
    case 'load':
      return { vus: VUS_MED, duration: DUR_MED, thresholds: baseThresholds() };
    case 'stress':
      return {
        thresholds: baseThresholds(),
        stages: [
          { duration: '2m', target: VUS_LOW },
          { duration: '3m', target: VUS_MED },
          { duration: '3m', target: Math.floor(VUS_HIGH / 2) },
          { duration: '2m', target: 0 },
        ],
      };
    case 'spike':
      return {
        thresholds: baseThresholds(),
        stages: [
          { duration: '30s', target: VUS_LOW },
          { duration: '10s', target: VUS_HIGH },
          { duration: '2m', target: VUS_HIGH },
          { duration: '2m', target: 0 },
        ],
      };
    case 'soak':
      return { vus: Math.floor(VUS_MED / 2), duration: DUR_LONG, thresholds: baseThresholds() };
    case 'breakpoint':
      return {
        thresholds: baseThresholds(),
        stages: [
          { duration: '1m', target: VUS_LOW },
          { duration: '1m', target: VUS_MED },
          { duration: '1m', target: Math.floor(VUS_MED * 2) },
          { duration: '1m', target: Math.floor(VUS_HIGH * 2) },
          { duration: '1m', target: 0 },
        ],
      };
    default:
      return { vus: VUS_LOW, duration: '30s', thresholds: baseThresholds() };
  }
})();

function baseThresholds() {
  return {
    http_req_failed: ['rate<0.05'], // < 5% errors
    http_req_duration: [
      'p(90)<500', // 90% < 500ms
      'p(99)<2000', // 99% < 2s
    ],
  };
}

// Weighted mix across classic and cats-effect endpoints
const ROUTES = [
  { method: 'GET', path: '/expensive-call', weight: 2 },
  { method: 'POST', path: '/items', weight: 1 },
  { method: 'GET', path: '/cats/hello', weight: 2 },
  { method: 'POST', path: '/cats/echo', weight: 1 },
  { method: 'PUT', path: '/cats/work', weight: 1 },
  { method: 'DELETE', path: '/cats/bye', weight: 1 },
];

function pickRoute() {
  const total = ROUTES.reduce((a, r) => a + r.weight, 0);
  let rnd = Math.random() * total;
  for (const r of ROUTES) {
    if ((rnd -= r.weight) <= 0) return r;
  }
  return ROUTES[0];
}

export default function () {
  const r = pickRoute();
  let res;
  switch (r.method) {
    case 'GET':
      res = http.get(`${BASE_URL}${r.path}`);
      break;
    case 'POST':
      res = http.post(`${BASE_URL}${r.path}`, JSON.stringify({ name: 'demo' }), {
        headers: { 'Content-Type': 'application/json' },
      });
      break;
    case 'PUT':
      res = http.put(`${BASE_URL}${r.path}`, null);
      break;
    case 'DELETE':
      res = http.del(`${BASE_URL}${r.path}`);
      break;
  }

  const label = `${r.method} ${r.path}`;
  const ok = (() => {
    if (r.path === '/items') {
      return res && (res.status === 200 || res.status === 500)
    }
    if (r.path.startsWith('/cats/')) {
      return res && [200, 400, 404, 500, 504].includes(res.status)
    }
    return res && res.status === 200
  })();
  check(res, { [label + ' status ok']: () => ok });

  sleep(0.1);
}
