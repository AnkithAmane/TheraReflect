# TheraReflect

A mental-health platform connecting patients with licensed therapists. Features AI-powered journal analysis for emotional wellbeing tracking.

## Tech Stack

- **Backend**: Spring Boot 3.2.5 (Java 17/21) + Maven
- **Frontend**: Next.js 15 + React 19 + Tailwind CSS 4
- **Database**: MySQL 8.0
- **AI Service**: Flask + Hugging Face Transformers (emotion analysis & text summarization)

## Prerequisites

- **Java**: 17 or 21
- **Node.js**: 18+
- **Python**: 3.8+
- **Maven**: 3.6+
- **MySQL**: 8.0

## Architecture

```
TheraReflect/
├── src/                      # Spring Boot backend
├── frontend/therareflect/     # Next.js frontend
├── ai_service/               # Flask AI service
└── setup_database.sql         # Database schema (reference)
```

---

## Installation

### 1. Install MySQL (Fedora)

```bash
# Install MySQL server and client
sudo dnf install mysql mysql-server

# Start and enable MySQL
sudo systemctl start mysqld
sudo systemctl enable mysqld

# Check status
sudo systemctl status mysqld
```

### 2. Set MySQL Root Password

```bash
# Option A: Using mysql_secure_installation (recommended)
sudo mysql_secure_installation

# Option B: Set password manually
sudo mysql -e "ALTER USER 'root'@'localhost' IDENTIFIED BY 'YourPasswordHere';"
```

### 3. Create Database

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS therapereflect_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

### 4. Configure Database Password

Edit `src/main/resources/application-local.properties`:

```properties
spring.datasource.password=YourPasswordHere
```

Replace `YourPasswordHere` with the password you set in step 2.

### 5. Install Node.js Dependencies

```bash
cd frontend/therareflect
npm install
```

### 6. Install Python Dependencies (AI Service)

```bash
cd ai_service
pip install -r requirements.txt
```

---

## Running the Application

### Start MySQL (if not running)

```bash
sudo systemctl start mysqld
```

### Terminal 1: Start Backend

```bash
cd /home/ankith/projects/TheraReflect
mvn spring-boot:run
```

Backend runs on: http://localhost:8081

### Terminal 2: Start Frontend

```bash
cd frontend/therareflect
npm run dev
```

Frontend runs on: http://localhost:3000

### Terminal 3: Start AI Service (Optional)

The AI service provides emotion analysis for journal entries. If not running, the app uses fallback mock analysis.

```bash
cd ai_service
python app.py
```

AI Service runs on: http://localhost:5000

---

## Access Points

| Service | URL |
|---------|-----|
| Frontend (Next.js) | http://localhost:3000 |
| Backend (Spring Boot) | http://localhost:8081 |
| MySQL Database | localhost:3306 |
| AI Service | http://localhost:5000 |

---

## IntelliJ IDEA Setup

### 1. Open Project

1. Open IntelliJ IDEA
2. Select **File → Open**
3. Navigate to `/home/ankith/projects/TheraReflect`
4. Select **Open as Project**
5. Choose **Import as Maven project** when prompted

### 2. Configure Project SDK

1. Go to **File → Project Structure → Project**
2. Set **SDK** to Java 17 or 21
3. Set **Language level** to 17
4. Click **Apply** then **OK**

### 3. Configure Maven

1. Go to **File → Settings → Build, Execution, Deployment → Build Tools → Maven**
2. Ensure **Maven home path** is set correctly
3. Check **Import Maven projects automatically**

### 4. Run the Application

1. Find `MentalHealthApplication.java` in the project explorer
2. Right-click on the file
3. Select **Run 'MentalHealthApplication'**

Alternatively:
1. Go to **Run → Edit Configurations**
2. Click **+** and select **Spring Boot**
3. Set the main class: `com.example.mentalhealth.MentalHealthApplication`
4. Click **Apply** and **OK**
5. Click the green play button to run

### 5. Verify Backend

Check the console output. You should see:
```
Started MentalHealthApplication in X.XX seconds
```

---

## Database Schema

The application uses Hibernate's auto-DDL to create tables on startup. Tables created:

- `patient` - Patient accounts
- `therapist` - Therapist accounts
- `journal_entry` - Journal entries with AI analysis
- `request` - Therapist-patient connections

For manual setup, see `setup_database.sql`.

---

## How to Generate JWT_SECRET

The JWT_SECRET is used for authentication. Generate one using:

```bash
# Option 1: OpenSSL (recommended)
openssl rand -base64 64

# Option 2: Python
python3 -c "import secrets; print(secrets.token_urlsafe(64))"

# Option 3: Node.js
node -e "console.log(require('crypto').randomBytes(64).toString('base64'))"
```

Copy the output and set it in your `.env` file (if using environment variables).

---

## Troubleshooting

### MySQL Connection Failed

1. Verify MySQL is running: `sudo systemctl status mysqld`
2. Check port 3306 is accessible: `sudo ss -tlnp | grep 3306`
3. Test connection manually:
   ```bash
   mysql -u root -p -e "SHOW DATABASES;"
   ```
4. Check password in `application-local.properties`

### Backend Won't Start

1. Ensure Java 17+ is installed: `java -version`
2. Ensure Maven is installed: `mvn -version`
3. Verify MySQL is running first
4. Check `application-local.properties` for correct credentials

### Frontend Build Failed

1. Delete node_modules and reinstall:
   ```bash
   cd frontend/therareflect
   rm -rf node_modules
   npm install
   ```
2. Clear Next.js cache:
   ```bash
   rm -rf .next
   ```

### AI Service Not Responding

The AI service is optional - the app falls back to mock analysis if unavailable. To test:

```bash
curl -X POST http://localhost:5000/analyze \
  -H "Content-Type: application/json" \
  -d '{"text":"I feel sad today"}'
```

---

## Project Structure

```
TheraReflect/
├── src/
│   ├── main/
│   │   ├── java/com/example/mentalhealth/
│   │   │   ├── controller/     # REST controllers
│   │   │   ├── entity/         # JPA entities
│   │   │   ├── repository/      # JPA repositories
│   │   │   ├── service/        # Business logic
│   │   │   └── MentalHealthApplication.java
│   │   └── resources/
│   │       ├── application-local.properties
│   │       └── templates/       # Thymeleaf templates
├── frontend/therareflect/
│   ├── src/
│   │   ├── app/               # Next.js app directory
│   │   └── components/         # React components
│   └── package.json
├── ai_service/
│   ├── app.py                 # Flask AI service
│   └── requirements.txt       # Python dependencies
└── pom.xml                    # Maven configuration
```

---

## Security Notes

- Never commit `.env` or sensitive credentials
- Use strong passwords for MySQL
- Change default passwords before production deployment
- Enable HTTPS in production

---

## Future Enhancements

- Replace custom SHA-256 password hashing with BCrypt
- Add JWT-based API authentication
- Appointment booking UI with calendar integration
- Real-time chat (WebSockets) and video integration
