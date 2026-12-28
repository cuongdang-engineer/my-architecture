import http from 'k6/http';
import { check } from 'k6';

const PROFILES = {
  smoke: [{ target: 10, duration: '5s' }, { target: 10, duration: '25s' }],
  load: [{ target: 100, duration: '10s' }, { target: 100, duration: '50s' }],
  stress: [
    { target: 200, duration: '30s' },
    { target: 500, duration: '30s' },
    { target: 1000, duration: '30s' },
    { target: 1500, duration: '30s' },
  ],
  spike: [
    { target: 50, duration: '20s' },
    { target: 800, duration: '5s' },
    { target: 800, duration: '20s' },
    { target: 50, duration: '5s' },
    { target: 50, duration: '20s' },
  ],
};

const APP_URL = __ENV.APP_URL;
const PLAYER_COUNT = 100000;

export const options = {
  scenarios: {
    spins: {
      executor: 'ramping-arrival-rate',
      startRate: 10,
      timeUnit: '1s',
      preAllocatedVUs: 50,
      maxVUs: 1000,
      stages: PROFILES[__ENV.PROFILE],
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<100', 'p(99)<200'],
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
  },
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
  systemTags: ['status', 'method', 'name', 'scenario', 'check', 'expected_response'],
};

function randomUuid() {
  return 'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replace(/x/g, () => Math.floor(Math.random() * 16).toString(16));
}

export default function () {
  const playerId = `player-${1 + Math.floor(Math.random() * PLAYER_COUNT)}`;
  const response = http.post(`${APP_URL}/players/${playerId}/spins`, JSON.stringify({ requestId: randomUuid() }), {
    headers: { 'Content-Type': 'application/json' },
    tags: { name: 'spin' },
    timeout: '10s',
  });
  check(response, { 'spin answered with 200': (answer) => answer.status === 200 });
}
