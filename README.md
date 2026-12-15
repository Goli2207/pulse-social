# PulseSocial — Full-Stack Java (Spring Boot) + MySQL Photo & Video Platform

A full-stack social media web application built with **Java 21 / Spring Boot 3.4**, **MySQL or PostgreSQL**, **Spring Data JPA**, **Spring Security (JWT)**, and a responsive **HTML/CSS/JS** frontend.

## Features

- **User Accounts & Profiles**: Register, log in (BCrypt + JWT), upload profile avatars, edit display name and bio, and search creators.
- **Post Photos & Videos**: Multipart upload up to 100 MB (JPG, PNG, GIF, WEBP, MP4, WEBM, MOV) with drag-and-drop preview and HTTP `Range` byte-streaming for smooth video seeking.
- **Like & Emoji Reactions**: React to any post with `LIKE` (👍), `LOVE` (❤️), `HAHA` (😂), `WOW` (😮), `SAD` (😢), or `ANGRY` (😡). Clicking the same reaction toggles it off; picking another updates it atomically via a unique `(post_id, user_id)` constraint.
- **Comments**: View, post, and delete comments on any photo or video.
- **Follow System**: Follow/unfollow creators from the feed, sidebar, search dropdown, or profile pages; filter the feed by **For You**, **Following**, **Photos**, or **Videos**; inspect **Followers** and **Following** lists.

## Project Structure

- `pom.xml` — Maven dependencies (Spring Web, Spring Data JPA, Spring Security, Validation, MySQL/PostgreSQL drivers, Cloudinary, JJWT)
- `database/schema.sql` — MySQL 8 DDL (`users`, `posts`, `reactions`, `comments`, `follows`)
- `src/main/java/com/pulsesocial/`
  - `model/` — JPA entities (`User`, `Post`, `Reaction`, `Comment`, `Follow`) & enums (`MediaType`, `ReactionType`)
  - `repository/` — Spring Data JPA repositories
  - `security/` — `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig`, `CurrentUserAccessor`
  - `service/` — `UserService`, `PostService`, `FollowService`, `MediaStorageService`
  - `controller/` — `AuthController`, `PostController`, `MediaController`, `ReactionController`, `CommentController`, `UserController`
- `src/main/resources/static/` — Frontend (`index.html`, `css/styles.css`, `js/app.js`)

## Running Locally on macOS (Homebrew)

1. **Install Maven and MySQL** (OpenJDK 25 is already installed at `/opt/homebrew/opt/openjdk`; install `maven` and `mysql` if not present):
   ```bash
   brew install maven mysql
   brew services start mysql
   ```
   Ensure Homebrew OpenJDK is on your `PATH` (if `java -version` reports missing runtime):
   ```bash
   export PATH="/opt/homebrew/opt/openjdk/bin:$PATH"
   ```

2. **Initialize MySQL database** (optional — Hibernate also auto-creates tables if `pulse_social` exists or via `createDatabaseIfNotExist=true`):
   ```bash
   mysql -u root < database/schema.sql
   ```

3. **Configure local secrets and run the Spring Boot app**:
   ```bash
   cp .env.example .env
   ```
   Replace `DB_PASS` and `JWT_SECRET` in `.env` with private values. Keep `.env` out of version control. Load the settings and run the app:
   ```bash
   set -a
   . ./.env
   set +a
   mvn spring-boot:run
   ```

4. **Open in browser**:
   Visit [http://localhost:8080](http://localhost:8080).

## Running with Docker Compose

```bash
cp .env.example .env
# Replace DB_PASS and JWT_SECRET in .env before starting the containers.
docker compose up --build
```
Then open [http://localhost:8080](http://localhost:8080).

## Split cloud hosting (Neon + Render + Vercel + Cloudinary)

The app can run without your computer staying on. This setup uses Neon for PostgreSQL, Render for the Spring Boot API, Vercel for the existing static HTML/CSS/JS frontend, and Cloudinary for uploaded photos and videos. The app keeps MySQL support for local development; production selects PostgreSQL with `DB_URL`. Hibernate creates or updates the production schema on startup. This creates a fresh cloud database; it does not copy data from an existing local MySQL database.

Free plans have quotas and can change. Neon Free suspends database compute after inactivity; Render Free spins the API down after 15 minutes without traffic and can take about a minute to wake. Render's free service has an ephemeral filesystem, so production media must use Cloudinary. This is a hobby deployment, not an always-on or guaranteed-uptime production service. Review [Neon's pricing](https://neon.com/pricing), [Render's free-instance limits](https://render.com/docs/free), [Vercel's plans](https://vercel.com/pricing), and [Cloudinary's plans](https://cloudinary.com/pricing) before launch.

1. Push the project to a Git provider that can be connected to both Render and Vercel. Keep secrets out of the repository.
2. Create a Neon project and select the pooled endpoint in its Connect dialog. In Render, set `DB_URL` to `jdbc:postgresql://<pooled-host>/<database>?sslmode=require`, `DB_USER` to the Neon role, and `DB_PASS` to its password. Use the `-pooler` hostname; do not put credentials in `DB_URL`.
3. Create a Cloudinary account and copy its `CLOUDINARY_URL` from the product environment settings. Treat this URL as a secret.
4. In Render, create a Blueprint from the repository. The checked-in `render.yaml` configures the Docker web service and prompts for:
   - `DB_URL`, `DB_USER`, and `DB_PASS` from Neon.
   - `JWT_SECRET`, generated with `openssl rand -hex 32`.
   - `CLOUDINARY_URL` from Cloudinary.
   - `CORS_ALLOWED_ORIGINS`, initially `https://*.vercel.app` or the exact Vercel production origin.
5. In Vercel, import the same repository with the repository root as the project root. Add `API_BASE_URL` in every Vercel environment you will deploy, using the Render service's HTTPS URL, such as `https://pulse-social-api.onrender.com`, and deploy. The build uses the checked-in `vercel.json` and requires this URL.
6. If you used the wildcard CORS origin while setting up Vercel, replace it in Render with the exact production Vercel origin when known, then redeploy the API. Open the Vercel URL to use the app.

The Vercel API base URL is public configuration; database passwords, JWT secret, and Cloudinary URL belong only in the provider secret settings. Uploaded assets are sent to Cloudinary by the backend, and their secure URLs and Cloudinary public IDs are stored in the database.

## Alternative: single VM hosting (Oracle Cloud)

The app can also run as a single Docker Compose stack on an Oracle Cloud Always Free VM, with MySQL and uploads stored in persistent Docker volumes. Always Free resource availability and eligibility are not guaranteed. Oracle requires identity and payment-card verification; accounts left idle for 30 days or more may be suspended or terminated. See [Oracle Cloud Free Tier](https://www.oracle.com/cloud/free/) for current terms.

1. Create an Oracle Cloud Free Tier account and an Always Free Ubuntu ARM VM in your home region. Assign it a public IPv4 address. Do not select paid resources.
2. Use the VM's public IPv4 address as a free [nip.io](https://nip.io/) hostname, in the form `PUBLIC_IP.nip.io` (for example, `203.0.113.10.nip.io`). nip.io resolves the hostname to the embedded IP; no separate DNS account is needed.
3. In the VM's network security list, allow inbound TCP ports 80 and 443 from the internet. Keep SSH (port 22) restricted to your own IP when possible. Install Docker Engine and its Compose plugin using Docker's [official Ubuntu instructions](https://docs.docker.com/engine/install/ubuntu/).
4. Copy this project to the VM, then from the project directory create the production environment file and generate unique secrets:

   ```bash
   cp .env.production.example .env
   openssl rand -hex 32
   ```

   Replace `YOUR_VM_PUBLIC_IP` in `DOMAIN` with the VM's public IPv4 address. Generate separate values for `DB_PASS`, `MYSQL_ROOT_PASSWORD`, and `JWT_SECRET`; `openssl rand -hex 32` can be run once for each value. Keep `.env` private and set its permissions to `600`.
5. Start the production stack:

   ```bash
   docker compose -f docker-compose.prod.yml up -d --build
   ```

   Caddy obtains and renews the HTTPS certificate automatically. Once DNS has updated, open `https://PUBLIC_IP.nip.io`.

The production stack keeps MySQL private to Docker, persists database and media files in Docker volumes, and requires non-default passwords and a JWT secret. Back up the `mysql_data` and `uploads_data` volumes regularly. This is a hobby deployment, not a guaranteed-uptime production service.

## REST API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/auth/register` | Public | Register a new account |
| `POST` | `/api/auth/login` | Public | Log in and get JWT |
| `GET` | `/api/auth/me` | Required | Get current user profile |
| `GET` | `/api/posts?filter=all\|following\|photos\|videos&page=0&size=10` | Optional | Paginated feed |
| `POST` | `/api/posts` | Required | Upload photo/video (`multipart/form-data`) |
| `DELETE` | `/api/posts/{postId}` | Owner | Delete a post and its media file |
| `GET` | `/api/media/{filename}` | Public | Stream locally stored photo/video (supports `Range`; local storage mode) |
| `POST` | `/api/posts/{postId}/reactions` | Required | Toggle/switch reaction (`LIKE`, `LOVE`, `HAHA`, `WOW`, `SAD`, `ANGRY`) |
| `GET` | `/api/posts/{postId}/comments` | Public | List comments for a post |
| `POST` | `/api/posts/{postId}/comments` | Required | Add a comment |
| `DELETE` | `/api/comments/{commentId}` | Owner | Delete a comment |
| `GET` | `/api/users/{username}` | Optional | View user profile |
| `PUT` | `/api/users/me` | Required | Update display name, bio, or avatar |
| `GET` | `/api/users/search?q=...` | Optional | Search users |
| `GET` | `/api/users/suggested` | Optional | Suggested creators to follow |
| `POST` | `/api/users/{userId}/follow` | Required | Toggle follow/unfollow |
| `GET` | `/api/users/{userId}/followers` | Optional | List followers |
| `GET` | `/api/users/{userId}/following` | Optional | List following |
