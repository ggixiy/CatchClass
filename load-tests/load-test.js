import http from 'k6/http';
import { check, sleep, fail } from 'k6';
import exec from 'k6/execution';

const BASE = __ENV.BASE_URL || 'https://catchclass.duckdns.org';
const MODE = __ENV.MODE || 'speed';

const scenarios = {
    speed: {
        executor: 'per-vu-iterations',
        vus: 1,
        iterations: 70,
    },
    ratelimit: {
        executor: 'per-vu-iterations',
        vus: 1,
        iterations: 40,
        exec: 'bruteForce',
    },
    load: {
        executor: 'ramping-vus',
        startVUs: 0,
        stages: [
            { duration: '30s', target: 10 },
            { duration: '1m', target: 25 },
            { duration: '1m', target: 50 },
            { duration: '1m', target: 50 },
            { duration: '30s', target: 0 },
        ],
    },
};

export const options = {
    scenarios: { [MODE]: scenarios[MODE] },
    thresholds: MODE === 'ratelimit' ? { checks: ['rate==1.0'] } : {
        http_req_failed: ['rate<0.01'],
        http_req_duration: ['p(95)<500'],
    },
};

if (MODE === 'ratelimit') {
    http.setResponseCallback(http.expectedStatuses(401, 429));
}

const ALLOWED_FAILURES = 5;

export function bruteForce(data) {
    const attempt = exec.scenario.iterationInTest + 1;
    const res = http.post(`${BASE}/api/auth/login`,
        JSON.stringify({ email: data.email, password: 'wrong-password-1!' }),
        { headers: { 'Content-Type': 'application/json' } });
    if (attempt <= ALLOWED_FAILURES) {
        check(res, { 'спроби 1–5: відмова через неправильні дані (401)': (r) => r.status === 401 });
    } else {
        check(res, { 'спроби 6–40: вхід заблоковано (429)': (r) => r.status === 429 });
    }
}

export function setup() {
    if (MODE === 'ratelimit') return { email: `ratelimit-${Date.now()}@example.com` };
    if (!__ENV.EMAIL || !__ENV.PASSWORD) {
        fail('Вкажіть EMAIL і PASSWORD тестового облікового запису через -e EMAIL=... -e PASSWORD=...');
    }
    const res = http.post(`${BASE}/api/auth/login`,
        JSON.stringify({ email: __ENV.EMAIL, password: __ENV.PASSWORD }),
        { headers: { 'Content-Type': 'application/json' } });
    if (res.status !== 200) {
        fail(`Не вдалося увійти: статус ${res.status}`);
    }
    return { token: res.json('accessToken') };
}

export default function (data) {
    const params = { headers: { Authorization: `Bearer ${data.token}` } };
    const now = new Date();
    const from = new Date(now.getFullYear(), now.getMonth(), 1).toISOString();
    const to = new Date(now.getFullYear(), now.getMonth() + 1, 1).toISOString();

    const responses = http.batch([
        ['GET', `${BASE}/api/users/me`, null, { ...params, tags: { name: 'profile' } }],
        ['GET', `${BASE}/api/meetings?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`, null, { ...params, tags: { name: 'meetings' } }],
        ['GET', `${BASE}/api/courses`, null, { ...params, tags: { name: 'courses' } }],
    ]);
    responses.forEach((r) => check(r, { 'статус 200': (res) => res.status === 200 }));

    sleep(MODE === 'load' ? 1 : 0.2);
}