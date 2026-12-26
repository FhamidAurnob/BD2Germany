import assert from 'node:assert/strict';
import { test } from 'node:test';
import { dueItems, email } from './digest.mjs';

const facts = new Map([['p1', { id: 'p1', deadlines: [{ semester: 'Winter', closes: '07-15' }] }], ['gone', { id: 'gone', discontinued: true, deadlines: [] }]]);
const remind = (over = {}) => ({ key: 'p1|Winter2027|2027-07-15', title: 'M.Sc. One', date: '2027-07-15', via: 'uni-assist', url: 'https://uni.example/x', ...over });
const due = (data, today, since, daysBefore = [30, 14, 7, 1]) => dueItems({ data, daysBefore, facts, today, since });

test('sends on the reminder day only', () => {
  const data = { deadlineReminders: [remind()] };
  assert.equal(due(data, '2027-07-08', '2027-07-07')[0].days, 7);
  assert.equal(due(data, '2027-07-09', '2027-07-08').length, 0);
  assert.equal(due(data, '2027-07-14', '2027-07-13')[0].days, 1);
});
test('a skipped day is made up for, a second run the same day sends nothing', () => {
  const data = { deadlineReminders: [remind()] };
  assert.equal(due(data, '2027-07-10', '2027-07-07')[0].days, 5);
  assert.equal(due(data, '2027-07-08', '2027-07-08').length, 0);
  assert.equal(due(data, '2027-07-16', '2027-07-13').length, 0); // already over
});
test('uses the date the site knows now, and says so', () => {
  const [x] = due({ deadlineReminders: [remind({ key: 'p1|Winter2027|2027-07-31', date: '2027-07-31' })] }, '2027-07-08', '2027-07-07');
  assert.equal(x.date, '2027-07-15');
  assert.match(x.note, /31 July 2027/);
});
test('applications count until they are sent, and are not listed twice', () => {
  const app = (over) => ({ id: 'a', program: 'One', university: 'U', programId: 'p1', status: 'Preparing', deadline: '15 Jul 2027', ...over });
  assert.equal(due({ apps: [app()] }, '2027-07-08', '2027-07-07').length, 1);
  assert.equal(due({ apps: [app({ status: 'Applied' })] }, '2027-07-08', '2027-07-07').length, 0);
  assert.equal(due({ apps: [app()], deadlineReminders: [remind()] }, '2027-07-08', '2027-07-07').length, 1);
});
test('broken account data never stops the run', () => {
  assert.deepEqual(due({ deadlineReminders: 'x', apps: [null, {}], reminders: [{ text: 'a', date: 'soon' }] }, '2027-07-08', '2027-07-07'), []);
});
test('a title cannot add lines or headers to the email', () => {
  const m = email(due({ deadlineReminders: [remind({ title: 'One\r\nBcc: x@example.com' })] }, '2027-07-08', '2027-07-07'));
  assert.equal(m.subject, 'In 7 days: One Bcc: x@example.com');
  assert.match(m.text, /15 July 2027 \(in 7 days\)/);
  assert.match(m.text, /#\/account/);
});
