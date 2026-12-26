
import { useEffect, useRef, useState } from "react";
import "./App.css";

const API_URL = "https://krikbuzz-backend-3zod.onrender.com";
const WS_URL = "wss://krikbuzz-backend-3zod.onrender.com/ws";

function App() {
  const [page, setPage] = useState("login");

  const [user, setUser] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem("krikbuzzUser") || "null");
    } catch {
      return null;
    }
  });

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [name, setName] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const [match, setMatch] = useState(null);
  const [balls, setBalls] = useState([]);
  const [connection, setConnection] = useState("Connecting...");
  const [apiStatus, setApiStatus] = useState("Loading match...");

  const [predictionInnings, setPredictionInnings] = useState("1");
  const [predictionOver, setPredictionOver] = useState("");
  const [predictionBucket, setPredictionBucket] = useState("0-5");
  const [predictionLoading, setPredictionLoading] = useState(false);
  const [predictionMessage, setPredictionMessage] = useState("");
  const [predictionError, setPredictionError] = useState("");

  const [leaderboard, setLeaderboard] = useState([]);
  const [leaderboardLoading, setLeaderboardLoading] = useState(false);
  const [leaderboardError, setLeaderboardError] = useState("");

  const [chatMessages, setChatMessages] = useState([]);
  const [chatText, setChatText] = useState("");
  const [chatLoading, setChatLoading] = useState(false);
  const [chatError, setChatError] = useState("");

  const [cleanupLoading, setCleanupLoading] = useState(false);
  const [cleanupMessage, setCleanupMessage] = useState("");
  const [cleanupError, setCleanupError] = useState("");

  const [askQuestion, setAskQuestion] = useState("");
  const [askAnswer, setAskAnswer] = useState("");
  const [askLoading, setAskLoading] = useState(false);
  const [askError, setAskError] = useState("");
  const [askSnapshotTime, setAskSnapshotTime] = useState("");

  const lastSeq = useRef(0);
  const leaderboardRequestRef = useRef(false);
  const leaderboardQueuedRef = useRef(false);

  const isAdmin =
    user?.role === "ADMIN" ||
    user?.role === "ROLE_ADMIN";

  async function handleAuth(event) {
    event.preventDefault();
    setError("");
    setLoading(true);

    try {
      const endpoint =
        page === "login" ? "/api/auth/login" : "/api/auth/signup";

      const body =
        page === "login"
          ? { email, password }
          : { name, email, password };

      const response = await fetch(`${API_URL}${endpoint}`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Accept: "application/json"
        },
        body: JSON.stringify(body)
      });

      const responseText = await response.text();
      let data = {};

      if (responseText) {
        try {
          data = JSON.parse(responseText);
        } catch {
          data = { message: responseText };
        }
      }

      if (!response.ok) {
        throw new Error(
          data.message ||
          data.error ||
          `Authentication failed. HTTP ${response.status}`
        );
      }

      if (!data.token || !data.user) {
        throw new Error("Invalid login response from server.");
      }

      localStorage.setItem("krikbuzzToken", data.token);
      localStorage.setItem("krikbuzzUser", JSON.stringify(data.user));

      setUser(data.user);
      setPassword("");
    } catch (err) {
      setError(err.message || "Something went wrong");
    } finally {
      setLoading(false);
    }
  }

  function logout() {
    localStorage.removeItem("krikbuzzToken");
    localStorage.removeItem("krikbuzzUser");

    setUser(null);
    setMatch(null);
    setBalls([]);
    setLeaderboard([]);
    setChatMessages([]);
    setChatText("");
    setPredictionMessage("");
    setPredictionError("");
    setLeaderboardError("");
    setChatError("");
    setCleanupMessage("");
    setCleanupError("");
    setAskQuestion("");
    setAskAnswer("");
    setAskError("");
    setAskSnapshotTime("");

    lastSeq.current = 0;
    leaderboardQueuedRef.current = false;
    setPage("login");
  }

  async function loadLeaderboard() {
    const token = localStorage.getItem("krikbuzzToken");
    if (!token) return;

    if (leaderboardRequestRef.current) {
      leaderboardQueuedRef.current = true;
      return;
    }

    leaderboardRequestRef.current = true;

    try {
      do {
        leaderboardQueuedRef.current = false;
        setLeaderboardLoading(true);
        setLeaderboardError("");

        const response = await fetch(
          `${API_URL}/api/matches/demo/predictions/leaderboard`,
          {
            headers: {
              Authorization: `Bearer ${token}`,
              Accept: "application/json"
            },
            cache: "no-store"
          }
        );

        if (!response.ok) {
          throw new Error(`Leaderboard API error: ${response.status}`);
        }

        const data = await response.json();
        setLeaderboard(Array.isArray(data) ? data : []);
      } while (leaderboardQueuedRef.current);
    } catch (err) {
      setLeaderboardError(err.message);
    } finally {
      leaderboardRequestRef.current = false;
      setLeaderboardLoading(false);
    }
  }

  async function loadChatMessages() {
    const token = localStorage.getItem("krikbuzzToken");
    if (!token) return;

    try {
      const response = await fetch(
        `${API_URL}/api/matches/demo/chat`,
        {
          headers: {
            Authorization: `Bearer ${token}`,
            Accept: "application/json"
          },
          cache: "no-store"
        }
      );

      if (!response.ok) {
        throw new Error(`Chat API error: ${response.status}`);
      }

      const data = await response.json();

      if (Array.isArray(data)) {
        setChatMessages(
          data
            .sort(
              (a, b) =>
                new Date(a.createdAt) - new Date(b.createdAt)
            )
            .slice(-50)
        );
      }
    } catch (err) {
      console.error("Chat loading error:", err);
      setChatError("Unable to load chat messages.");
    }
  }

  async function sendChatMessage(event) {
    event.preventDefault();

    const text = chatText.trim();
    const token = localStorage.getItem("krikbuzzToken");

    if (!token || !text) return;

    if (text.length > 500) {
      setChatError("Message cannot exceed 500 characters.");
      return;
    }

    setChatLoading(true);
    setChatError("");

    try {
      const response = await fetch(
        `${API_URL}/api/matches/demo/chat`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${token}`
          },
          body: JSON.stringify({ text })
        }
      );

      const data = await response.json().catch(() => ({}));

      if (!response.ok) {
        throw new Error(
          data.message ||
          data.error ||
          (response.status === 429
            ? "Maximum 5 messages allowed in 10 seconds."
            : "Unable to send message.")
        );
      }

      setChatMessages((previous) => {
        if (previous.some((message) => message.id === data.id)) {
          return previous;
        }

        return [...previous, data].slice(-50);
      });

      setChatText("");
    } catch (err) {
      setChatError(err.message);
    } finally {
      setChatLoading(false);
    }
  }

  async function cleanupChatMessages() {
    const token = localStorage.getItem("krikbuzzToken");

    if (!token) {
      setCleanupError("Please login again.");
      return;
    }

    const confirmed = window.confirm(
      "Permanently delete abusive chat messages? This action cannot be undone."
    );

    if (!confirmed) return;

    setCleanupLoading(true);
    setCleanupMessage("");
    setCleanupError("");

    try {
      const response = await fetch(
        `${API_URL}/api/matches/demo/chat/cleanup`,
        {
          method: "DELETE",
          headers: {
            Authorization: `Bearer ${token}`,
            Accept: "application/json"
          }
        }
      );

      const data = await response.json().catch(() => ({}));

      if (!response.ok) {
        throw new Error(
          data.message ||
          data.error ||
          `Cleanup failed: ${response.status}`
        );
      }

      setCleanupMessage(
        `${data.deletedCount} abusive messages deleted successfully.`
      );

      await loadChatMessages();
    } catch (err) {
      setCleanupError(err.message);
    } finally {
      setCleanupLoading(false);
    }
  }

  async function askMatchQuestion(event) {
    event.preventDefault();

    const question = askQuestion.trim();
    const token = localStorage.getItem("krikbuzzToken");

    if (!token || !question) return;

    if (question.length > 300) {
      setAskError("Question cannot exceed 300 characters.");
      return;
    }

    setAskLoading(true);
    setAskError("");
    setAskAnswer("");
    setAskSnapshotTime("");

    try {
      const response = await fetch(
        `${API_URL}/api/matches/demo/ask`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${token}`
          },
          body: JSON.stringify({ question })
        }
      );

      const data = await response.json().catch(() => ({}));

      if (!response.ok) {
        throw new Error(
          data.message ||
          data.error ||
          "Unable to get an AI answer. Please try again."
        );
      }

      const answer = data.answer || "No answer received.";

      const timestampMatch = answer.match(
        /Score snapshot captured at:\s*([^\n]+)/
      );

      setAskSnapshotTime(
        timestampMatch ? timestampMatch[1].trim() : ""
      );

      const cleanAnswer = answer
        .replace(/Score snapshot captured at:[^\n]*\n?/i, "")
        .replace(/Match:[^\n]*\n?/i, "")
        .replace(/Match Status:[^\n]*\n?/i, "")
        .replace(/Current Innings:[^\n]*\n?/i, "")
        .replace(/^[^:\n]+:\s*\d+\/\d+\s+in\s+[\d.]+\s+overs\s*\n?/gim, "")
        .replace(/Target:[^\n]*\n?/i, "")
        .replace(/Runs needed:[^\n]*\n?/i, "")
        .replace(/Balls remaining:[^\n]*\n?/i, "")
        .replace(/Note:[^\n]*\n?/i, "")
        .replace(/AI Answer:\s*/gi, "")
        .trim();

      setAskAnswer(cleanAnswer || "No AI explanation received.");
    } catch (err) {
      setAskError(err.message);
    } finally {
      setAskLoading(false);
    }
  }

  useEffect(() => {
    if (!user) return;

    let socket = null;
    let reconnectTimer = null;
    let refreshTimer = null;
    let leaderboardTimer = null;
    let isActive = true;

    async function loadMatch() {
      try {
        const response = await fetch(`${API_URL}/api/matches`, {
          cache: "no-store"
        });

        if (!response.ok) {
          throw new Error(`Match API error: ${response.status}`);
        }

        const matches = await response.json();
        const demoMatch = matches.find((item) => item.id === "demo");

        if (!demoMatch) {
          throw new Error("Demo match not found");
        }

        if (isActive) {
          setMatch(demoMatch);
          setApiStatus("Match data connected");
        }
      } catch (err) {
        console.error("Match API error:", err);

        if (isActive) {
          setApiStatus("Unable to load match data");
        }
      }
    }

    function connectWebSocket() {
      if (!isActive) return;

      const wsUrl = `${WS_URL}?matchId=demo&since=${lastSeq.current}`;

      try {
        socket = new WebSocket(wsUrl);

        socket.onopen = () => {
          if (isActive) setConnection("LIVE");
        };

        socket.onmessage = (event) => {
          try {
            const message = JSON.parse(event.data);

            if (message.type === "ball" && message.ball) {
              const ball = message.ball;

              if (ball.seq <= lastSeq.current) return;

              lastSeq.current = ball.seq;

              setBalls((previous) =>
                [ball, ...previous].slice(0, 20)
              );

              loadMatch();
            }

            if (message.type === "chat" && message.chat) {
              const chat = message.chat;

              setChatMessages((previous) => {
                if (previous.some((item) => item.id === chat.id)) {
                  return previous;
                }

                return [...previous, chat].slice(-50);
              });
            }
          } catch (err) {
            console.error("Invalid WebSocket message:", err);
          }
        };

        socket.onclose = () => {
          if (isActive) {
            setConnection("Reconnecting...");
            reconnectTimer = setTimeout(connectWebSocket, 3000);
          }
        };

        socket.onerror = (err) => {
          console.error("WebSocket error:", err);

          if (isActive) {
            setConnection("Connection error");
          }
        };
      } catch (err) {
        console.error("WebSocket connection failed:", err);

        if (isActive) {
          setConnection("Reconnecting...");
          reconnectTimer = setTimeout(connectWebSocket, 3000);
        }
      }
    }

    loadMatch();
    loadLeaderboard();
    loadChatMessages();
    connectWebSocket();

    refreshTimer = setInterval(() => {
      loadMatch();
    }, 5000);

    leaderboardTimer = setInterval(() => {
      loadLeaderboard();
    }, 15000);

    return () => {
      isActive = false;

      clearTimeout(reconnectTimer);
      clearInterval(refreshTimer);
      clearInterval(leaderboardTimer);

      if (socket) {
        socket.onclose = null;
        socket.close();
      }
    };
  }, [user]);

  const selectedInningsBalls = match
    ? Number(predictionInnings) === 1
      ? match.team1Balls
      : match.team2Balls
    : 0;

  const nextOver =
    Math.floor((selectedInningsBalls || 0) / 6) + 1;

  async function submitPrediction(event) {
    event.preventDefault();

    setPredictionMessage("");
    setPredictionError("");

    const token = localStorage.getItem("krikbuzzToken");

    if (!token) {
      setPredictionError("Please sign in again.");
      return;
    }

    if (!match) {
      setPredictionError("Match data is not available.");
      return;
    }

    setPredictionLoading(true);

    try {
      const response = await fetch(
        `${API_URL}/api/matches/demo/predictions`,
        {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${token}`
          },
          body: JSON.stringify({
            innings: Number(predictionInnings),
            over: Number(predictionOver || nextOver),
            bucket: predictionBucket
          })
        }
      );

      const data = await response.json().catch(() => ({}));

      if (!response.ok) {
        throw new Error(
          data.message ||
          data.error ||
          "Prediction submission failed."
        );
      }

      setPredictionMessage(
        data.message || "Prediction submitted successfully!"
      );

      loadLeaderboard();
    } catch (err) {
      setPredictionError(err.message);
    } finally {
      setPredictionLoading(false);
    }
  }

  if (!user) {
    return (
      <div className="app">
        <header>
          <h1>🏏 Krikbuzz Live</h1>
          <p>Your Live Cricket Match Centre</p>
        </header>

        <main className="dashboard auth-card">
          <h2>{page === "login" ? "Welcome Back" : "Create Account"}</h2>

          <p>
            {page === "login"
              ? "Sign in to continue"
              : "Join Krikbuzz Live"}
          </p>

          <form onSubmit={handleAuth}>
            {page === "signup" && (
              <input
                type="text"
                placeholder="Your name"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
              />
            )}

            <input
              type="email"
              placeholder="Email address"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
            />

            <input
              type="password"
              placeholder="Password (minimum 8 characters)"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              minLength={8}
              required
            />

            {error && <p className="error-message">{error}</p>}

            <button type="submit" disabled={loading}>
              {loading
                ? "Please wait..."
                : page === "login"
                ? "Sign In"
                : "Create Account"}
            </button>
          </form>

          <p className="auth-switch">
            {page === "login"
              ? "New to Krikbuzz? "
              : "Already have an account? "}

            <button
              className="text-button"
              onClick={() => {
                setError("");
                setPage(page === "login" ? "signup" : "login");
              }}
            >
              {page === "login" ? "Sign Up" : "Sign In"}
            </button>
          </p>
        </main>
      </div>
    );
  }

  return (
    <div className="app">
      <header className="main-header">
        <div>
          <h1>🏏 Krikbuzz Live</h1>
          <p>Your Live Cricket Match Centre</p>
        </div>

        <div className="user-area">
          <span>{user.name || user.email}</span>
          <button onClick={logout}>Logout</button>
        </div>
      </header>

      <main className="dashboard">
        <div className="live-status">
          <span className="live-dot"></span>
          {match?.status === "COMPLETED"
            ? "COMPLETED"
            : connection}
        </div>

        <h2>
          {match
            ? `${match.team1} vs ${match.team2}`
            : "India vs Australia"}
        </h2>
        <p>Live Demo Match</p>

        {match ? (
          <section className="scoreboard">
            <div>
              <h3>{match.team1}</h3>
              <strong>
                {match.team1Runs}/{match.team1Wickets}
              </strong>
              <p>
                {Math.floor(match.team1Balls / 6)}.
                {match.team1Balls % 6} Overs
              </p>
            </div>

            <div>
              <h3>{match.team2}</h3>
              <strong>
                {match.team2Runs}/{match.team2Wickets}
              </strong>
              <p>
                {Math.floor(match.team2Balls / 6)}.
                {match.team2Balls % 6} Overs
              </p>
            </div>
          </section>
        ) : (
          <p>{apiStatus}</p>
        )}

        {match?.status === "COMPLETED" && (
          <section className="match-result">
            <h2>🏆 Match Result</h2>

            <h3>
              {match.winnerTeam
                ? `${match.winnerTeam} Won!`
                : "Match Tied"}
            </h3>

            <p>{match.resultMessage || "Match completed"}</p>

            <p>
              Final Score: {match.team1} {match.team1Runs}/
              {match.team1Wickets} vs {match.team2} {match.team2Runs}/
              {match.team2Wickets}
            </p>
          </section>
        )}

        <section className="ask-section">
          <h3>🤖 Ask the Match AI</h3>
          <p>
            Ask questions about the current match and get AI-powered answers.
          </p>

          <form onSubmit={askMatchQuestion}>
            <input
              type="text"
              placeholder="Example: Who is leading the match?"
              value={askQuestion}
              onChange={(e) => {
                setAskQuestion(e.target.value);
                setAskError("");
              }}
              maxLength={300}
              aria-label="Ask a question about the match"
              required
            />

            <small>{askQuestion.length}/300 characters</small>

            {askError && (
              <p className="error-message">{askError}</p>
            )}

            {askAnswer && (
              <div className="ask-answer">
                <strong>Latest Simulated Score</strong>

                {match && (
                  <p>
                    {match.team1}: {match.team1Runs}/{match.team1Wickets}
                    {" · "}
                    {Math.floor(match.team1Balls / 6)}.
                    {match.team1Balls % 6} overs
                    <br />
                    {match.team2}: {match.team2Runs}/{match.team2Wickets}
                    {" · "}
                    {Math.floor(match.team2Balls / 6)}.
                    {match.team2Balls % 6} overs
                  </p>
                )}

                <strong>🤖 AI Answer</strong>
                <p>{askAnswer}</p>

                {askSnapshotTime && (
                  <small>
                    AI match data captured at: {askSnapshotTime}
                  </small>
                )}
              </div>
            )}

            <button
              type="submit"
              disabled={askLoading || !askQuestion.trim()}
            >
              {askLoading ? "Thinking..." : "Ask AI"}
            </button>
          </form>
        </section>

        <section className="predictions">
          <h3>🎯 Over Runs Prediction</h3>
          <p>Predict the total runs in an upcoming over.</p>

          <form onSubmit={submitPrediction}>
            <label htmlFor="prediction-innings">Innings</label>

            <select
              id="prediction-innings"
              value={predictionInnings}
              onChange={(e) => {
                setPredictionInnings(e.target.value);
                setPredictionOver("");
                setPredictionMessage("");
                setPredictionError("");
              }}
            >
              <option value="1">1st Innings</option>
              <option value="2">2nd Innings</option>
            </select>

            <label htmlFor="prediction-over">Over number</label>

            <input
              id="prediction-over"
              type="number"
              min={nextOver}
              max="50"
              value={predictionOver || nextOver}
              onChange={(e) => {
                setPredictionOver(e.target.value);
                setPredictionMessage("");
                setPredictionError("");
              }}
              required
            />

            <label htmlFor="prediction-bucket">Runs prediction</label>

            <select
              id="prediction-bucket"
              value={predictionBucket}
              onChange={(e) => {
                setPredictionBucket(e.target.value);
                setPredictionMessage("");
                setPredictionError("");
              }}
            >
              <option value="0-5">0–5 Runs</option>
              <option value="6-10">6–10 Runs</option>
              <option value="11+">11+ Runs</option>
            </select>

            {predictionMessage && (
              <p className="success-message">{predictionMessage}</p>
            )}

            {predictionError && (
              <p className="error-message">{predictionError}</p>
            )}

            <button
              type="submit"
              disabled={
                predictionLoading ||
                !match ||
                match.status !== "LIVE"
              }
            >
              {predictionLoading
                ? "Submitting..."
                : "Submit Prediction"}
            </button>
          </form>
        </section>

        <section className="leaderboard">
          <h3>🏆 Leaderboard</h3>
          <p>Top fans based on prediction points.</p>

          {leaderboardLoading && leaderboard.length === 0 && (
            <p>Loading leaderboard...</p>
          )}

          {leaderboardError && (
            <p className="error-message">{leaderboardError}</p>
          )}

          {!leaderboardLoading &&
            leaderboard.length === 0 &&
            !leaderboardError && (
              <p>
                No predictions scored yet. Be the first to earn points!
              </p>
            )}

          {leaderboard.length > 0 && (
            <div className="leaderboard-list">
              {leaderboard.map((entry) => (
                <div
                  className="leaderboard-item"
                  key={entry.email}
                >
                  <span>#{entry.rank}</span>
                  <strong>{entry.email}</strong>
                  <span>{entry.points} pts</span>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="chat-section">
          <h3>💬 Live Fan Chat</h3>
          <p>Chat with other fans watching this match.</p>

          {isAdmin && (
            <div className="admin-cleanup">
              <h4>Admin Chat Management</h4>
              <p>
                Remove previously stored abusive chat messages.
              </p>

              <button
                type="button"
                onClick={cleanupChatMessages}
                disabled={cleanupLoading}
              >
                {cleanupLoading
                  ? "Cleaning..."
                  : "Remove Abusive Messages"}
              </button>

              {cleanupMessage && (
                <p className="success-message">{cleanupMessage}</p>
              )}

              {cleanupError && (
                <p className="error-message">{cleanupError}</p>
              )}
            </div>
          )}

          <div
            className="chat-messages"
            aria-live="polite"
            aria-label="Live chat messages"
          >
            {chatMessages.length === 0 && (
              <p>No messages yet. Start the conversation!</p>
            )}

            {chatMessages.map((message) => (
              <div className="chat-message" key={message.id}>
                <strong>{message.userEmail}</strong>
                <p>{message.text}</p>
                <small>
                  {message.createdAt
                    ? new Date(message.createdAt).toLocaleTimeString()
                    : ""}
                </small>
              </div>
            ))}
          </div>

          {chatError && (
            <p className="error-message">{chatError}</p>
          )}

          <form onSubmit={sendChatMessage} className="chat-form">
            <input
              type="text"
              placeholder="Type your message..."
              value={chatText}
              onChange={(e) => {
                setChatText(e.target.value);
                setChatError("");
              }}
              maxLength={500}
              aria-label="Chat message"
              required
            />

            <button
              type="submit"
              disabled={chatLoading || !chatText.trim()}
            >
              {chatLoading ? "Sending..." : "Send"}
            </button>
          </form>

          <small>{chatText.length}/500 characters</small>
        </section>

        <section className="commentary">
          <h3>Ball-by-Ball Commentary</h3>

          {balls.length === 0 && (
            <p>Waiting for the next delivery...</p>
          )}

          {balls.map((ball) => (
            <div className="ball-item" key={ball.seq}>
              <span>
                {ball.innings === 1
                  ? "1st Innings"
                  : "2nd Innings"}
                {" · "}
                {ball.overNumber}.{ball.ballNumber}
              </span>

              <strong>{ball.commentary}</strong>
              <small>Ball #{ball.seq}</small>
            </div>
          ))}
        </section>
      </main>
    </div>
  );
}

export default App;
