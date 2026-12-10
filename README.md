# Поруч

Вебсервіс допомагає родинам військовослужбовців подавати заявки на побутові речі та стежити за їх виконанням. Координатор перевіряє заявки, а волонтер бере погоджену заявку в роботу й фіксує виконання.

[Як запустити «Поруч» на своєму комп’ютері](#запуск-через-docker-compose)

## Запуск через Docker Compose

GitHub зберігає вихідний код. Щоб відкрити сервіс за адресою `127.0.0.1`, спочатку запусти його на своєму комп’ютері. Docker Compose збере застосунок і запустить PostgreSQL. Окремо встановлювати Java, Maven і PostgreSQL для цього способу не потрібно.

### 1. Підготуй Docker і відкрий папку проєкту

1. На Windows встанови [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/), відкрий його й дочекайся запуску. Потім відкрий PowerShell і виконай `docker version` та `docker compose version`. У відповіді на першу команду мають бути розділи **Client** і **Server**.
2. Якщо код уже є на комп’ютері, відкрий папку `volunteer-family-support` у Провіднику. Інакше на [сторінці репозиторію](https://github.com/Nerial2904/volunteer-family-support) натисни **Code → Download ZIP**, розпакуй архів і відкрий папку `volunteer-family-support-main`. Якщо користуєшся Git, можеш виконати `git clone https://github.com/Nerial2904/volunteer-family-support.git` і перейти в папку `volunteer-family-support`.
3. Відкрий PowerShell у папці, де лежать `docker-compose.yml`, `Dockerfile` і `.env.example`. У Провіднику можна ввести `powershell` в адресний рядок цієї папки й натиснути Enter. Усі команди нижче виконуй у цьому вікні.

### 2. Налаштуй перший запуск

Створи `.env` поруч із `docker-compose.yml` і відкрий його в Блокноті. Якщо `.env` уже є, команда збереже його вміст.

```powershell
if (-not (Test-Path -LiteralPath .env)) {
    Copy-Item -LiteralPath .env.example -Destination .env
}
notepad.exe .env
```

Заповни `.env` за зразком. Заміни обидва значення `replace-…` на власні паролі. Адреси в цій інструкції використовують порт `8087`.

```dotenv
DB_PASSWORD=replace-with-your-database-password
DEMO_PASSWORD=replace-with-your-demo-password
APP_PORT=8087
SPRING_PROFILES_ACTIVE=dev
```

| Параметр | Що вказати |
| --- | --- |
| `DB_PASSWORD` | Окремий пароль PostgreSQL. Compose передасть його і базі, і застосунку. |
| `DEMO_PASSWORD` | Пароль для всіх трьох демоакаунтів. Від 12 символів до 72 байтів у UTF-8. Для простого заповнення можна використати довгий пароль з латинських літер і цифр. |
| `APP_PORT` | `8087`. Якщо порт уже зайнятий, обери, наприклад, `8088` і використовуй його в адресах. |
| `SPRING_PROFILES_ACTIVE` | Для локального демо використовуй `dev`. Compose вибирає цей профіль за замовчуванням. |

Збережи файл під назвою `.env`. У ньому містяться паролі, тому зберігай його локально.

### 3. Запусти й перевір сервіс

```powershell
docker compose config --quiet
docker compose up -d --build
docker compose ps -a
```

На першому запуску Docker завантажить образи, а Maven завантажить залежності. Compose спочатку дочекається готовності бази `db`, потім запустить застосунок `app`. У `docker compose ps -a` очікуй стан `Up` для `app` та `Up … (healthy)` для `db`.

Перед входом відкрий [перевірку стану](http://127.0.0.1:8087/actuator/health). Коли застосунок готовий, у відповіді буде `"status":"UP"`. Якщо щойно запустив контейнери, зачекай кілька секунд і повтори перевірку.

### 4. Увійди до демо

Відкрий [сторінку входу](http://127.0.0.1:8087/login). Обери логін із таблиці та введи пароль із рядка `DEMO_PASSWORD` у своєму `.env`.

| Логін | Роль | Що можна перевірити |
| --- | --- | --- |
| `family` | Родина | Подати заявку, відкрити її картку та переглянути історію. |
| `coordinator` | Координатор | Погодити або відхилити заявку, змінити каталог. |
| `volunteer` | Волонтер | Взяти погоджену заявку в роботу й позначити її виконаною. |

Для короткої демонстрації створи заявку як `family`, вийди й погодь її як `coordinator`. Потім увійди як `volunteer`, відкрий погоджену заявку, візьми її в роботу й познач виконаною. На першому запуску профіль `dev` також створює вигадані заявки для перегляду.

- [Головна сторінка](http://127.0.0.1:8087/)
- [Кабінет](http://127.0.0.1:8087/dashboard)
- [Swagger UI](http://127.0.0.1:8087/swagger) після входу. Для запитів до API натисни **Authorize** і введи логін та пароль потрібної ролі.

Пароль `Demo` діє для раніше налаштованого локального стенда. Після самостійного запуску через Compose пароль визначає `DEMO_PASSWORD` із твого `.env`.

### Як зупинити або запустити повторно

- Щоб зупинити контейнери, виконай `docker compose stop`. База й заявки збережуться.
- Щоб відновити роботу з тією ж конфігурацією, виконай `docker compose up -d`.
- Після оновлення коду виконай `docker compose up -d --build`. Після зміни `DEMO_PASSWORD` достатньо `docker compose up -d`, щоб Compose застосував нову конфігурацію й застосунок оновив пароль демоакаунтів.

### Якщо щось не відкривається

| Що бачиш | Що перевірити |
| --- | --- |
| PowerShell не розпізнає `docker` або не може під’єднатися до сервера Docker | Відкрий Docker Desktop, дочекайся запуску й виконай `docker version` у новому вікні PowerShell. |
| Compose повідомляє `no configuration file provided` | Виконай `Get-ChildItem -Force` і перевір, що ти в папці з `docker-compose.yml`. |
| Compose повідомляє `Set DB_PASSWORD in .env` | Перевір, що файл називається `.env`, лежить біля `docker-compose.yml` і містить заповнений рядок `DB_PASSWORD`. |
| Docker повідомляє, що порт зайнятий | Зміни `APP_PORT` на `8088` в `.env`, виконай `docker compose up -d` і відкрий [вхід на порту 8088](http://127.0.0.1:8088/login). |
| Браузер не під’єднується або `app` має стан `Exited` | Виконай `docker compose ps -a` і `docker compose logs --tail=100 app db`. Перевір порт і першу помилку в журналі. |
| Сторінка входу є, але пароль відхилено | Перевір логін, `DEMO_PASSWORD` і профіль `dev`. Після зміни `.env` знову виконай `docker compose up -d`. Якщо на 8087 працює попереднє демо, перевір порт свого контейнера командою `docker compose ps`. |
| У журналі `password authentication failed for user "family_support"` після зміни `DB_PASSWORD` | Для вже створеної бази віднови в `.env` пароль, з яким її ініціалізували, і виконай `docker compose up -d`. Пароль наявної бази змінюється в PostgreSQL. |

## REST API

| Ресурс | Методи |
| --- | --- |
| `/api/requests` | `GET`, `POST` |
| `/api/requests/{id}` | `GET`, `PUT`, `DELETE` |
| `/api/requests/{id}/items` | `GET`, `POST` |
| `/api/requests/{id}/items/{positionId}` | `GET`, `DELETE` |
| `/api/requests/{id}/review`, `/assignment`, `/completion` | `PUT` |
| `/api/catalog/categories` | `GET` |
| `/api/catalog/items` | `GET`, `POST` |
| `/api/catalog/items/{id}` | `GET`, `PUT`, `DELETE` |

`GET /api/requests` приймає `q`, `status` і `page`. Нумерація сторінок починається з нуля. API використовує HTTP Basic і JSON, а помилки повертає як `application/problem+json`. Вебформи використовують вхід за логіном і паролем та захист CSRF.

## Розробка й тести

Якщо запускаєш без Docker, потрібні JDK 21, Maven і запущений PostgreSQL. Виконай `mvn -version` і перевір, що Maven використовує Java 21. У PostgreSQL створи порожню базу `family_support` та користувача `family_support`, який є її власником. Якщо використовуєш інший порт, базу або користувача, підстав свої значення.

У PowerShell з папки, де лежить `pom.xml`, виконай команди нижче. Заміни рядки `replace-…` на фактичний пароль PostgreSQL і власний пароль демоакаунтів.

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/family_support'
$env:DB_USER = 'family_support'
$env:DB_PASSWORD = 'replace-with-your-database-password'
$env:DEMO_PASSWORD = 'replace-with-your-demo-password'
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:SERVER_PORT = '8087'
mvn spring-boot:run
```

Flyway створить таблиці під час запуску. Дочекайся повідомлення `Started SupportApplication` і відкрий [сторінку входу](http://127.0.0.1:8087/login). Щоб зупинити сервер, натисни Ctrl+C у цьому вікні. Щоб окремо запустити автоматичні тести, виконай `mvn test`.

Тести бізнес-правил використовують JUnit Jupiter 6 і Mockito, тести запитів до бази — `@DataJpaTest` з ізольованою H2, тести HTTP і прав доступу — `@WebMvcTest`. Версією JUnit керує Spring Boot. Для запуску тестів PostgreSQL і Docker не потрібні. Міграції Flyway застосовуються під час запуску з PostgreSQL.

Код організовано в шари контролерів, сервісів і репозиторіїв. Під час призначення волонтера сервіс блокує рядок заявки в межах транзакції. Це запобігає одночасному призначенню двох волонтерів. Flyway створює шість таблиць і перевіряє цілісність зв’язків.

Профіль `prod` використовує окрему базу, яку задають через оточення. Він запускається без демоданих і Swagger UI. Для вебвходу цього профілю потрібен HTTPS, оскільки cookie сесії позначено як `Secure`.
