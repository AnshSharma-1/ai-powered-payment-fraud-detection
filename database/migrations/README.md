# Database migration

`V1__add_payment_version.sql` adds the optimistic-lock version column required by
the payment approval/rejection concurrency protection.

Pre-flight checks (run against the target PostgreSQL database):

```sql
SELECT current_database(), current_user;
SELECT column_name, data_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'payment'
ORDER BY ordinal_position;
```

Apply only after confirming the target database and taking a backup:

```bash
psql "$DB_URL" -v ON_ERROR_STOP=1 -f database/migrations/V1__add_payment_version.sql
```

Then start the application with `spring.jpa.hibernate.ddl-auto=validate` (the
production default) so a missing or incompatible schema stops startup instead
of being changed implicitly.
