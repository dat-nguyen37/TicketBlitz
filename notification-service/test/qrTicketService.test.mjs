import assert from 'node:assert/strict';
import test from 'node:test';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const {
  qrTicketService,
  signTicketPayload,
  verifyTicketSignature,
} = require('../dist/services/qrTicketService.js');
const { eTicketRepository } = require('../dist/repositories/eTicketRepository.js');

test('HMAC-SHA256 ticket signature passes for valid ticket and fails if tampered', () => {
  const ticket = {
    ticketCode: 'TB-ORD001-A1-AABBCC',
    orderId: 'order-123',
    eventId: 'event-456',
    seatCode: 'A1',
    userId: 'user-789',
    signature: '',
  };
  ticket.signature = signTicketPayload(
    ticket.ticketCode,
    ticket.orderId,
    ticket.eventId,
    ticket.seatCode,
    ticket.userId
  );

  assert.equal(verifyTicketSignature(ticket), true);

  // Tamper seatCode -> must fail verification
  assert.equal(verifyTicketSignature({ ...ticket, seatCode: 'A2' }), false);

  // Tamper signature -> must fail verification
  assert.equal(
    verifyTicketSignature({ ...ticket, signature: '0'.repeat(ticket.signature.length) }),
    false
  );
});

test('issueTicketsForOrder generates Base64 PNG QR codes with valid HMAC signatures for ticket.issued', async () => {
  const originalBulkInsert = eTicketRepository.bulkInsertIgnoreDuplicates;
  let capturedInputs = [];

  eTicketRepository.bulkInsertIgnoreDuplicates = async (inputs) => {
    capturedInputs = inputs;
    return inputs.map((item, idx) => ({ _id: `mock-${idx}`, ...item }));
  };

  try {
    const result = await qrTicketService.issueTicketsForOrder({
      orderId: '11111111-1111-1111-1111-111111111111',
      orderCode: 'SEED99001A',
      userId: '22222222-2222-2222-2222-222222222222',
      eventId: '33333333-3333-3333-3333-333333333333',
      eventName: 'Neon Horizon Live Tour',
      venue: 'My Dinh Stadium',
      eventStartTime: new Date().toISOString(),
      tickets: [
        { seatCode: 'A1', tierName: 'VIP', price: 2500000 },
        { seatCode: 'B2', tierName: 'Standard', price: 1200000 },
      ],
    });

    assert.equal(result.length, 2);
    assert.equal(capturedInputs.length, 2);

    for (const ticket of result) {
      assert.ok(ticket.ticketCode.startsWith('TB-'));
      assert.ok(ticket.qrCodeDataUrl.startsWith('data:image/png;base64,'));
      assert.equal(ticket.status, 'VALID');
      assert.equal(verifyTicketSignature(ticket), true);
    }
  } finally {
    eTicketRepository.bulkInsertIgnoreDuplicates = originalBulkInsert;
  }
});
