// POST /api/assistant: the study assistant's server side. It keeps the AI key out of the public page.
// Nothing a student sends is stored or logged here.
import official from '../../docs/data/official-facts.json' with { type: 'json' };
import programs from '../../docs/data/programs.json' with { type: 'json' };
import details from '../../docs/data/program-details.json' with { type: 'json' };
import { setDetails } from '../../docs/js/facts.js';
import { GUIDES } from '../../docs/js/guides.js';
import { handle } from '../lib/assistant.mjs';

setDetails(details);
const data = { facts: official.facts, programs: programs.programs, guides: GUIDES };

export default (req) => handle(req, { env: process.env, data });

export const config = {
  path: '/api/assistant',
  // Many students share one mobile IP address, so this only stops scripts.
  rateLimit: { windowLimit: 12, windowSize: 60, aggregateBy: ['ip', 'domain'] },
};
