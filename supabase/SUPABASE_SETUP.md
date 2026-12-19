# إعداد Supabase لـ OstoraDz2

1. أنشئ مشروعاً جديداً في https://supabase.com وانسخ `Project URL` و`anon` / `publishable key` (لا تضع `service_role` أو `sb_secret_*` في التطبيق أبداً).
2. في لوحة Supabase: **Authentication → Providers → Email**: تأكد من تفعيل **Email** (تسجيل الدخول وإنشاء الحساب بالبريد الإلكتروني وكلمة المرور مفعّلان في `AuthManager.kt` دون الحاجة إلى `GOOGLE_WEB_CLIENT_ID`).
3. راجع ملف الترحيل الموحد [20261218000000_init.sql](migrations/20261218000000_init.sql) قبل نشره على قاعدة البيانات الفعلية:
   ```bash
   npx supabase login
   npx supabase link --project-ref YOUR_REF
   npx supabase db push
   ```
4. انشر دالة الذكاء الاصطناعي:
   ```bash
   npx supabase secrets set GEMINI_API_KEY=YOUR_KEY AI_DAILY_LIMIT=60
   npx supabase functions deploy gemini-proxy
   ```
5. اختبر السياسات محلياً على PostgreSQL باستخدام `supabase/tests/mock_auth.sql` ثم `supabase/tests/rls_test.sql`.
6. أضف القيم إلى `.env` (محلياً) وإلى أسرار GitHub Actions:
   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY`
7. حساب المشرف مضبوط في `public.is_admin()` وفي `OstoraRepository.ADMIN_EMAIL` على `laminedz.19@gmail.com` بشرط تأكيد البريد الإلكتروني.
