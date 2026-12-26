# 🏏 Krikbuzz Live

### Your Live Cricket Match Centre

Krikbuzz Live is a full-stack cricket match centre built using React and Spring Boot. It provides live-style cricket updates, ball-by-ball commentary, fan predictions, leaderboard, live chat, and AI-powered match assistance.

## 🌐 Live Demo

- **Frontend:** https://krikbuzz-live-p5mx.onrender.com
- **Backend:** https://krikbuzz-backend-3zod.onrender.com
- **Health Check:** https://krikbuzz-backend-3zod.onrender.com/api/health

## ✨ Features

- User registration, login and JWT authentication.
- Role-based access control for Admin and Student users.
- Live-style cricket scoreboard.
- Ball-by-ball commentary.
- WebSocket-based match updates.
- Over runs prediction.
- Prediction scoring and leaderboard.
- Live fan chat.
- Admin chat management.
- Gemini-powered Ask Match AI.
- Responsive React interface.

## 🛠️ Technology Stack

### Frontend
- React
- JavaScript
- Vite
- CSS

### Backend
- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA
- JWT Authentication
- WebSocket

### Database and Deployment
- PostgreSQL
- Render
- GitHub

### AI
- Google Gemini API

## 📁 Project Structure

```text
Krikbuzz-Live/
├── backend/
│   ├── src/
│   ├── pom.xml
│   └── mvnw
├── frontend/
│   ├── src/
│   ├── package.json
│   └── index.html
├── README.md
└── ARCHITECTURE.md
```

## ⚙️ Run Locally

### Prerequisites
- Java 21
- Node.js and npm
- PostgreSQL

### Backend Setup

```powershell
cd backend
```

Configure these environment variables:

```text
DB_URL
DB_USERNAME
DB_PASSWORD
JWT_SECRET
ADMIN_EMAIL
ADMIN_PASSWORD
GEMINI_API_KEY
```

Run:

```powershell
.\mvnw.cmd spring-boot:run
```

### Frontend Setup

Open another terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open the Vite URL displayed in the terminal.

## 🧪 Testing Status

The following checks were manually performed on the deployed application:

| Test | Result |
|---|---|
| Backend health endpoint | Passed |
| User login | Passed |
| Admin login | Passed |
| Live scoreboard and commentary | Passed |
| Prediction submission | Passed |
| Prediction scoring | Passed |
| Leaderboard display | Passed |
| Ask Match AI | Passed |
| Admin controls visibility | Passed |
| Normal user admin API restriction | Passed (403 Forbidden) |

## 🤖 AI Integration

Google Gemini API powers the Ask Match AI feature. Users can ask questions about the current match, and the application provides answers using captured match information.

## ⚠️ Current Limitations

- Match scores and ball events are simulated demo data, not a real-time cricket data feed.
- AI responses depend on the available match information and configured Gemini API.

## 👩‍💻 Developer

**Anjali Battena**

- GitHub: https://github.com/AnjaliBattena
- Project Repository: https://github.com/AnjaliBattena/Krikbuzz-Live

---

Built with Java, Spring Boot, React, PostgreSQL, WebSocket, and Google Gemini.
