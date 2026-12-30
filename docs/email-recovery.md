# Email recovery after post-send persistence failure

The MailProvider.send operation is deliberately separated from persistence of
the SENT state. If SMTP or another provider reports success but the database
update fails, the system does not automatically retry SMTP delivery because the
provider send may already have succeeded.

The email remains in PROCESSING and no retry/DLQ event is created. Operators
must reconcile it by:

1. Confirming provider-side delivery using provider logs or delivery evidence.
2. Updating the persisted state only through a controlled reconciliation
   operation.
3. Recording the reconciliation actor, reason and timestamp in the transition
   audit.

The system does not claim exactly-once SMTP delivery. Provider idempotency
must be implemented before any reconciliation strategy can safely suppress
duplicate sends automatically.
