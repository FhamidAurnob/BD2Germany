// Combines what this browser has with what the account has. No Firebase here, so it can be tested alone.

/** Store keys that follow the student to other devices. Keep in step with firebase/firestore.rules. */
export const SYNC_KEYS = ['saved', 'apps', 'checklist', 'profile', 'reminders', 'deadlineReminders', 'germanGrade'];

const join = (field, remote, local) => [...new Map([...remote, ...local].map((x) => [x[field], x])).values()];

/**
 * Used only when both sides changed since the last sync. Nothing a student added is dropped:
 * lists are joined, and where both have the same entry this browser's version is kept.
 */
export function merge(key, remote, local) {
  if (remote == null) return local;
  if (local == null) return remote;
  if (key === 'saved' || key === 'checklist') return [...new Set([...remote, ...local])];
  if (key === 'apps' || key === 'reminders') return join('id', remote, local);
  if (key === 'deadlineReminders') return join('key', remote, local);
  if (key === 'profile') return { ...remote, ...local };
  return local;
}

/**
 * What to do with one key.
 *   remote  { value, at } from the account, or null     local  this browser's value, or null
 *   seen    `at` of the account copy we last synced     dirty  changed here since then
 * Returns { value, write, keep }: write = send to the account, keep = store in this browser.
 */
export function resolve(key, { remote, local, seen, dirty }) {
  if (!remote) return { value: local, write: local != null, keep: false };
  if (remote.at === seen) return { value: local, write: dirty && local != null, keep: false };
  if (!dirty) return { value: remote.value, write: false, keep: true };
  const value = merge(key, remote.value, local);
  return { value, write: true, keep: true };
}
