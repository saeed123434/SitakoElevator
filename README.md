<div dir="rtl">

# SitakoElevator 🇮🇷

> پلاگین آسانسور چندطبقه انیمیشن‌دار با منوی انتخاب طبقه و نام‌گذاری اختصاصی برای Paper 1.20.1

**نسخه:** `1.0.0` · **پلتفرم:** `Paper 1.20+` · **جاوا:** `17+` · **فایل‌های سورس:** `8 اصلی / 1 تست`

---

## نحوه کارکرد پلاگین

بلوک‌های آسانسور در یک ستون عمودی را به یک شفت چندطبقه متصل می‌کند. بازیکنان می‌توانند با پریدن/نشستن بین طبقات جابه‌جا شوند یا با راست‌کلیک، منوی انتخاب طبقه را با نام و توضیحات هر طبقه باز کنند.

## ویژگی‌های کلیدی

- پشتیبانی از طبقات نامحدود با نام و توضیحات دلخواه برای هر طبقه.
- منوی گرافیکی انتخاب طبقه علاوه بر حرکت سریع با Jump و Sneak.
- انیمیشن نرم، افکت صوتی و بررسی ایمنی مقصد.

## دستورات (Commands)

| دستور | نحوه استفاده | توضیح |
| :--- | :--- | :--- |
| `/elevator` | `/elevator <create|wand|edit|setname|setdesc|seticon|remove|list|gui|reload>` | Create, edit, and manage Sitako animated elevators |

## دسترسی‌ها (Permissions)

| نود دسترسی | پیش‌فرض | توضیح |
| :--- | :---: | :--- |
| `sitakoelevator.use` | `true` | Allows players to ride elevators and open the Floor Selector GUI |
| `sitakoelevator.admin` | `op` | Allows creating, editing, and removing elevator floors |

## تنظیمات و پیش‌نیازها

- بخش‌های `config.yml`: `prefix`، `animation`، `hints`، `defaults`

## بیلد و نصب (Build & Install)

</div>

```bash
mvn clean package
```

<div dir="rtl">

1. فایل `.jar` ساخته‌شده را از پوشه `target/` به پوشه `plugins/` سرور خود منتقل کنید.
2. سرور را ری‌استارت کنید تا فایل‌های تنظیمات پیش‌فرض ساخته شوند.

---

ساخته‌شده با ❤️ توسط **saeed1234** 🇮🇷 — توسعه‌دهنده پلاگین‌های اختصاصی ماینکرفت (**TakoMC / Sitako**)

</div>
