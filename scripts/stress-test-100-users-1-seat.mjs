/**
 * TicketBlitz Concurrency Stress Test:
 * 100 concurrent users attempting to hold the EXACT SAME seat at the exact same millisecond.
 *
 * Usage:
 *   node scripts/stress-test-100-users-1-seat.mjs [concurrency=100]
 */
import crypto from 'node:crypto';

const TICKET_SERVICE_URL = process.env.TICKET_SERVICE_URL || 'http://localhost:8081';
const CONCURRENCY = Number.parseInt(process.argv[2] || '100', 10);

async function jsonFetch(url, options = {}) {
  const start = performance.now();
  const res = await fetch(url, options);
  const elapsedMs = performance.now() - start;
  let body = null;
  try {
    body = await res.json();
  } catch {
    body = null;
  }
  return { status: res.status, body, elapsedMs };
}

async function pickAvailableTarget() {
  const { status, body } = await jsonFetch(`${TICKET_SERVICE_URL}/api/events?page=0&size=12`);
  if (status !== 200 || !body?.data?.items?.length) {
    throw new Error(`Failed to fetch events from ${TICKET_SERVICE_URL}: HTTP ${status}`);
  }

  for (const ev of body.data.items) {
    if (ev.availableSeats <= 0) continue;
    const seatRes = await jsonFetch(`${TICKET_SERVICE_URL}/api/events/${ev.id}/seats`);
    if (seatRes.status !== 200) continue;
    const availableSeat = seatRes.body?.data?.seats?.find((s) => s.status === 'AVAILABLE');
    if (availableSeat) {
      return { event: ev, seat: availableSeat };
    }
  }
  throw new Error('No AVAILABLE seat found across seeded events');
}

async function main() {
  console.log(`\n====================================================================`);
  console.log(` TicketBlitz Concurrency Test: ${CONCURRENCY} users -> 1 seat (Redisson Lock)`);
  console.log(` Target Service: ${TICKET_SERVICE_URL}`);
  console.log(`====================================================================\n`);

  const { event, seat } = await pickAvailableTarget();
  console.log(`Selected Event : ${event.title} (${event.id})`);
  console.log(`Selected Seat  : ${seat.seatCode} (${seat.tierName}) — currently ${seat.status}`);
  console.log(`Firing ${CONCURRENCY} simultaneous hold requests...\n`);

  const users = Array.from({ length: CONCURRENCY }, (_, idx) => ({
    index: idx + 1,
    userId: crypto.randomUUID(),
  }));

  const batchStart = performance.now();
  const results = await Promise.all(
    users.map(async (u) => {
      const res = await jsonFetch(`${TICKET_SERVICE_URL}/api/events/${event.id}/seats/hold`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-User-Id': u.userId,
        },
        body: JSON.stringify({ seatCodes: [seat.seatCode] }),
      });
      return { ...u, ...res };
    })
  );
  const totalElapsedMs = performance.now() - batchStart;

  const winners = results.filter((r) => r.status === 200);
  const conflicts = results.filter((r) => r.status === 409);
  const others = results.filter((r) => r.status !== 200 && r.status !== 409);

  const latencies = results.map((r) => r.elapsedMs).sort((a, b) => a - b);
  const avgMs = latencies.reduce((s, v) => s + v, 0) / latencies.length;
  const p95Ms = latencies[Math.floor(latencies.length * 0.95)] || 0;

  console.log(`--- RESULTS ---`);
  console.log(`Total Requests       : ${results.length}`);
  console.log(`Wall-Clock Time      : ${totalElapsedMs.toFixed(1)} ms`);
  console.log(
    `Latency (ms)         : min=${latencies[0].toFixed(1)} | avg=${avgMs.toFixed(1)} | p95=${p95Ms.toFixed(1)} | max=${latencies[latencies.length - 1].toFixed(1)}`
  );
  console.log(`HTTP 200 (WON LOCK)  : ${winners.length}`);
  console.log(`HTTP 409 (REJECTED)  : ${conflicts.length}`);
  console.log(`Other / 5xx Errors   : ${others.length}`);

  if (winners.length === 1) {
    const winner = winners[0];
    console.log(`\nWinner               : User #${winner.index} (${winner.userId})`);

    // Verify Redis Seat Map & real TTL
    const verify = await jsonFetch(`${TICKET_SERVICE_URL}/api/events/${event.id}/seats`);
    const liveSeat = verify.body?.data?.seats?.find((s) => s.seatCode === seat.seatCode);
    console.log(
      `Redis Verification   : status=${liveSeat?.status}, lockedBy=${liveSeat?.lockedByUserId}, holdRemainingSeconds=${liveSeat?.holdRemainingSeconds}s`
    );

    const ownerMatches = liveSeat?.lockedByUserId === winner.userId;
    console.log(`Owner Integrity      : ${ownerMatches ? 'PASS (100% match)' : 'FAIL'}`);

    // Clean up: release the seat so user can continue testing cleanly
    await jsonFetch(`${TICKET_SERVICE_URL}/api/events/${event.id}/seats/release`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-User-Id': winner.userId,
      },
      body: JSON.stringify({ seatCodes: [seat.seatCode] }),
    });
    console.log(`Cleanup              : Released seat ${seat.seatCode} back to AVAILABLE`);
  }

  const passed = winners.length === 1 && conflicts.length === CONCURRENCY - 1 && others.length === 0;
  console.log(`\nOVERALL VERDICT      : ${passed ? 'PASS — ZERO DOUBLE-BOOKING!' : 'FAIL'}\n`);
  process.exit(passed ? 0 : 1);
}

main().catch((err) => {
  console.error('Stress test crashed:', err);
  process.exit(1);
});
