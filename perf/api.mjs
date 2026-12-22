// Measures the API of a running copy: node perf/api.mjs [address] [seconds] [clients]
// It creates one account per client, each with a plan. Use it on a test copy, not on real data.
const [address = 'http://localhost:3000', seconds = '20', clients = '10'] = process.argv.slice(2);
const API = `${address}/api/v1`;

class Client {
  cookies = {};

  async call(method, path, body) {
    const headers = { Cookie: Object.entries(this.cookies).map(([name, value]) => `${name}=${value}`).join('; ') };
    if (method !== 'GET') headers['X-XSRF-TOKEN'] = this.cookies['XSRF-TOKEN'];
    if (body) headers['Content-Type'] = 'application/json';
    const response = await fetch(API + path, { method, headers, body: body && JSON.stringify(body) });
    for (const cookie of response.headers.getSetCookie()) {
      const [name, value] = cookie.split(';')[0].split(/=(.*)/);
      this.cookies[name] = value;
    }
    const text = await response.text();
    return { ok: response.ok, status: response.status, body: text && JSON.parse(text) };
  }

  async must(method, path, body) {
    const answer = await this.call(method, path, body);
    if (!answer.ok) throw new Error(`${method} ${path}: ${answer.status} ${JSON.stringify(answer.body)}`);
    return answer.body;
  }

  async setUp() {
    await this.call('GET', '/auth/csrf');
    await this.must('POST', '/auth/register', {
      displayName: 'Load test', email: `load-${crypto.randomUUID()}@example.com`, password: crypto.randomUUID(),
    });
    await this.call('GET', '/auth/csrf');
    const day = (ahead) => new Date(Date.now() + ahead * 864e5).toISOString().slice(0, 10);
    await this.must('PUT', '/me/profile', {
      candidateType: 'FRESHER', experienceYears: 0, targetRole: 'SDE-1', language: 'Java', selfRatedLevel: 'BEGINNER',
      interviewedBefore: false, startDate: day(0), targetDate: day(50), timezone: 'UTC',
    });
    const week = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
    await this.must('PUT', '/me/availability', { minutes: Object.fromEntries(week.map((name) => [name, 240])) });
    this.plan = (await this.must('POST', '/plans', { acceptTradeoffs: true, replaceCurrent: false })).id;
  }
}

const PATHS = [
  (client) => `/plans/${client.plan}/tasks`,
  (client) => `/plans/${client.plan}/replan/suggestion`,
  () => '/plans/active',
  () => '/revision/due',
  () => '/analytics/overview',
  () => '/analytics/topics',
  () => '/questions?size=20',
  () => '/questions/budget-pair',
];

const people = Array.from({ length: Number(clients) }, () => new Client());
for (const person of people) await person.setUp();

const times = new Map();
let errors = 0;
async function use(person, end, keep) {
  for (let i = 0; Date.now() < end; i++) {
    const path = PATHS[i % PATHS.length](person);
    const start = performance.now();
    const answer = await person.call('GET', path);
    if (!keep) continue;
    if (!answer.ok) errors++;
    const name = path.replace(person.plan, '{id}');
    times.set(name, [...(times.get(name) ?? []), performance.now() - start]);
  }
}
const everyone = (duration, keep) => Promise.all(people.map((person) => use(person, Date.now() + duration * 1000, keep)));
await everyone(8, false); // Java is slow until it has warmed up.
await everyone(Number(seconds), true);

const at = (sorted, share) => sorted[Math.floor(sorted.length * share)].toFixed(1);
const row = (name, list) => {
  const sorted = list.toSorted((a, b) => a - b);
  console.log(`| ${name} | ${list.length} | ${at(sorted, 0.5)} | ${at(sorted, 0.95)} |`);
};
const all = [...times.values()].flat();
console.log('| Request | Count | p50 ms | p95 ms |\n| --- | --- | --- | --- |');
for (const [name, list] of times) row(name, list);
row('All', all);
console.log(`\n${clients} clients, ${(all.length / Number(seconds)).toFixed(0)} requests a second, ${errors} errors`);
