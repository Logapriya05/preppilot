import { execFileSync } from 'node:child_process';
import { AxeBuilder } from '@axe-core/playwright';
import { expect, type Page, test } from '@playwright/test';

/** Changes the local database directly, only to make days pass. */
function sql(statement: string): string {
  return execFileSync(
    'docker', ['compose', 'exec', '-T', 'postgres', 'psql', '-tA', '-U', 'preppilot', 'preppilot', '-c', statement],
    { cwd: '..', encoding: 'utf8' },
  ).trim();
}

async function expectAccessible(page: Page) {
  await page.waitForLoadState('networkidle');
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, nodes }) => `${page.url()} ${id}: ${nodes[0]?.html}`)).toEqual([]);
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(overflow, `${page.url()} is wider than the screen`).toBeLessThanOrEqual(0);
}

async function register(page: Page): Promise<string> {
  const email = `e2e-${crypto.randomUUID()}@example.com`;
  await page.goto('/register');
  await page.getByLabel('Name').fill('Asha');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill('correct-horse-9');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Welcome, Asha' })).toBeVisible();
  return email;
}

/** The critical scenario of section 18.3 of the specification. */
test('a candidate goes from sign-up to an updated plan', async ({ page, browser }) => {
  const email = await register(page);

  await test.step('sets 50 days, four hours a day, Java and SDE-1', async () => {
    if (process.env.AI_DOWN) { // The typed goal needs the AI. Without it, the page must lead on to the form.
      await page.getByRole('link', { name: 'Describe your goal in a sentence' }).click();
      await page.getByLabel('Your goal').fill('Interview in 7 weeks, 4 hours a day');
      await page.getByRole('button', { name: 'Read my goal' }).click();
      await expect(page.getByRole('alert')).toContainText('AI help is not available');
      await expectAccessible(page);
      await page.getByRole('link', { name: 'fill in the form' }).click();
    } else {
      await page.getByRole('link', { name: 'Set your goal' }).click();
    }
    await page.getByLabel('Role you want').fill('SDE-1');
    await page.getByLabel('Language').fill('Java');
    const target = new Date(Date.now() + 49 * 864e5).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' });
    await page.getByLabel('Interview date').fill(target);
    await expectAccessible(page);
    await page.getByRole('button', { name: 'Save and set hours' }).click();
    for (const day of ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']) {
      await page.locator(`#${day}`).fill('240');
    }
    await expectAccessible(page);
    await page.getByRole('button', { name: 'Save and set preferences' }).click();
    await page.getByRole('button', { name: 'Save and rate topics' }).click();
    await expect(page.getByRole('button', { name: 'Save topics' })).toBeVisible();
    await expectAccessible(page);
    await page.getByRole('button', { name: 'Save topics' }).click();
    await expect(page).toHaveURL(/plan\/new/);
  });

  await test.step('takes the optional first test', async () => {
    await page.getByRole('link', { name: 'Tests' }).click();
    await page.getByRole('button', { name: 'Start the test' }).click();
    await expect(page.getByRole('heading', { name: 'First check' })).toBeVisible();
    await page.waitForTimeout(1500);
    await expectAccessible(page);
    await page.getByLabel('How sure do you feel? (optional)').selectOption('4');
    await page.getByRole('button', { name: 'Yes, solved' }).click();
    await expect(page.getByRole('button', { name: 'Question 1, solved' })).toBeVisible();
    await page.reload();
    await expect(page.getByRole('button', { name: 'Question 1, solved' })).toBeVisible();
    await page.getByRole('button', { name: 'Finish the test' }).click();
    await page.getByRole('button', { name: 'Finish anyway' }).click();
    await expect(page.getByRole('heading', { name: 'By topic' })).toBeVisible();
    await expectAccessible(page);
  });

  await test.step('reviews whether it fits and starts the plan', async () => {
    await page.goto('/plan/new');
    await expect(page.getByText(/Your plan uses/)).toBeVisible();
    await expectAccessible(page);
    await page.getByRole('button', { name: 'Start this plan' }).click();
    await expect(page.getByRole('heading', { name: /^Today/ })).toBeVisible();
  });

  await test.step('records questions with different outcomes', async () => {
    const untried = sql(`select id from questions where status = 'ACTIVE' and id not in (select question_id
      from question_attempts a join users u on u.id = a.user_id where u.email = '${email}') order by id limit 3`);
    const outcomes = ['On my own', 'With hints', 'Not solved'];
    for (const [index, id] of untried.split('\n').entries()) {
      const outcome = outcomes[index] ?? '';
      await page.goto(`/questions/${id}`);
      if (outcome === 'With hints') await page.getByRole('button', { name: 'Show the first hint' }).click();
      await page.getByText(outcome, { exact: true }).click();
      await expectAccessible(page);
      await page.getByRole('button', { name: 'Save result' }).click();
      await expect(page.getByText(/Saved\. Its next revision/)).toBeVisible();
    }
    await page.goto('/progress');
    await expect(page.getByText('questions tried')).toContainText('4');
    sql(`insert into topic_mastery_snapshots (id, user_id, topic_id, score, confidence, sample_size, model_version, calculated_at)
      select gen_random_uuid(), user_id, topic_id, 20, confidence, sample_size, model_version, calculated_at - interval '3 days'
      from topic_mastery_snapshots where user_id = (select id from users where email = '${email}')`);
    await page.reload();
    await page.getByRole('button', { name: /^Over time/ }).first().click();
    await expect(page.getByRole('img', { name: /^Score from 20/ })).toBeVisible();
    await expectAccessible(page);
    await page.goto('/revision');
    await expect(page.getByRole('heading', { name: 'Coming up' })).toBeVisible();
    await expectAccessible(page);
  });

  await test.step('gets on without the AI when it cannot be reached', async () => {
    // Needs a server whose AI address leads nowhere, as in CI.
    if (!process.env.AI_DOWN) return;
    await page.goto(`/questions/${sql("select id from questions where status = 'ACTIVE' order by id desc limit 1")}`);
    await page.getByRole('button', { name: 'Give me a hint' }).click();
    await expect(page.getByRole('alert')).toContainText('Everything else still works');
    await expect(page.getByRole('radio', { name: 'On my own' })).toBeEnabled();
  });

  await test.step('skips a task and says why', async () => {
    await page.goto('/plan');
    await page.getByRole('button', { name: 'Skip', exact: true }).last().click();
    await page.getByRole('button', { name: 'I know it already' }).click();
    await expect(page.getByText(/skipped: i know it already/)).toBeVisible();
    await expectAccessible(page);
  });

  await test.step('misses work and accepts an updated plan', async () => {
    sql(`update scheduled_tasks set date = date - 4 where plan_version_id in (select v.id from plan_versions v
      join plans p on p.id = v.plan_id join users u on u.id = p.user_id where u.email = '${email}')`);
    await page.goto('/home');
    await expectAccessible(page);
    await page.getByRole('link', { name: 'See an updated plan' }).click();
    await expect(page.getByRole('button', { name: 'Use this plan' })).toBeVisible();
    await expectAccessible(page);
    await page.getByRole('button', { name: 'Use this plan' }).click();
    await expect(page.getByRole('heading', { name: 'Earlier updates' })).toBeVisible();
    await expectAccessible(page);
    const versions = sql(`select string_agg(v.status, ',' order by v.version_number) from plan_versions v
      join plans p on p.id = v.plan_id join users u on u.id = p.user_id where u.email = '${email}'`);
    expect(versions).toBe('SUPERSEDED,ACTIVE');
    await page.getByRole('link', { name: 'Version 1' }).click();
    await expect(page.getByRole('heading', { name: 'Version 1 of your plan' })).toBeVisible();
    await expect(page.getByText(/not done$/).first()).toBeVisible();
    await expectAccessible(page);
  });

  await test.step('keeps the plan from everyone else', async () => {
    const plan = (await (await page.request.get('/api/v1/plans/active')).json()) as { id: string };
    const stranger = await browser.newContext();
    const other = await stranger.newPage();
    await register(other);
    expect((await other.request.get(`/api/v1/plans/${plan.id}/tasks`)).status()).toBe(404);
    await stranger.close();
  });

  await test.step('works on a phone', async () => {
    await page.setViewportSize({ width: 390, height: 800 });
    for (const path of ['/home', '/plan', '/plan/versions/1', '/revision', '/questions', '/tests', '/progress', '/account']) {
      await page.goto(path);
      await expectAccessible(page);
    }
  });
});

test('the pages before sign-in are accessible', async ({ page }) => {
  for (const path of ['/', '/login', '/register', '/forgot-password']) {
    await page.goto(path);
    await expectAccessible(page);
  }
});

test('an admin adds, finds and archives a question', async ({ page }) => {
  const email = await register(page);
  await page.goto('/admin');
  await expect(page.getByRole('heading', { name: 'This page doesn’t exist' })).toBeVisible();
  sql(`update users set role = 'ADMIN' where email = '${email}'`);
  await page.context().clearCookies();
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill('correct-horse-9');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByRole('link', { name: 'Admin' }).click();
  await expect(page.getByRole('heading', { name: 'Manage questions' })).toBeVisible();
  await expectAccessible(page);

  const title = `Check ${crypto.randomUUID()}`;
  await page.getByRole('link', { name: 'Add a question' }).click();
  await page.getByLabel('Title', { exact: true }).fill(title);
  await page.getByLabel('Statement').fill('Return the sum of two numbers.');
  await page.getByLabel('Main topic').selectOption('hashing');
  await page.getByLabel('Pattern').fill('Arithmetic');
  await page.getByLabel('Permission to use it').fill('Own work');
  await expectAccessible(page);
  await page.getByRole('button', { name: 'Save question' }).click();
  await expect(page.getByRole('status')).toHaveText(`Saved “${title}”.`);

  await page.getByLabel('Search titles').fill(title);
  await page.getByLabel('Status').selectOption('Draft');
  await page.getByRole('link', { name: title }).click();
  await page.getByText('Archived', { exact: true }).click();
  await page.getByRole('button', { name: 'Save question' }).click();
  await expect(page.getByText('No questions match these filters.')).toBeVisible();
  await expect(page.getByLabel('Search titles')).toHaveValue(title);

  await page.getByRole('link', { name: 'Import' }).click();
  await expect(page.getByRole('heading', { name: 'Import questions' })).toBeVisible();
  await page.getByRole('navigation', { name: 'Admin' }).getByRole('link', { name: 'Topics' }).click();
  await page.getByRole('link', { name: 'Arrays and strings' }).click();
  await page.getByRole('checkbox', { name: 'Graphs', exact: true }).check();
  await page.getByRole('button', { name: 'Save topic' }).click();
  await expect(page.getByRole('alert')).toContainText('depend on each other');

  for (const width of [1280, 390]) {
    await page.setViewportSize({ width, height: 800 });
    for (const path of ['/admin/questions', '/admin/questions/new', '/admin/topics', '/admin/topics/graphs', '/admin/import', '/admin/history']) {
      await page.goto(path);
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
      await expectAccessible(page);
    }
  }
});
