
import { useEffect, useRef, useState } from "react";
import "./App.css";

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

  const lastSeq = useRef(0);

  async function handleAuth(event) {
    event.preventDefault();

    setError("");
    setLoading(true);

    try {
      const endpoint =
        page === "login"
          ? "/api/auth/login"
          : "/api/auth/signup";

      const body =
        page === "login"
          ? { email, password }
          : { name, email, password };

      const response = await fetch(endpoint, {
        method: "POST",
        headers: {
          "Content-Type": "application/json"
        },
        body: JSON.stringify(body)
      });

      const data = await response.json();

      if (!response.ok) {
        throw new Error(data.message || "Authentication failed");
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
    setPredictionMessage("");
    setPredictionError("");
    lastSeq.current = 0;
    setPage("login");
  }

  useEffect(() => {
    if (!user) return;

    let socket = null;
    let reconnectTimer = null;
    let refreshTimer = null;
    let isActive = true;

    async function loadMatch() {
      try {
        const response = await fetch("/api/matches", {
          cache: "no-store"
        });

        if (!response.ok) {
          throw new Error(`Match API error: ${response.status}`);
        }

        const matches = await response.json();

        const demoMatch = matches.find(
          (item) => item.id === "demo"
        );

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

      const wsProtocol =
        window.location.protocol === "https:"
          ? "wss:"
          : "ws:";

      const wsUrl =
        `${wsProtocol}//${window.location.host}/ws?matchId=demo&since=${lastSeq.current}`;

      try {
        socket = new WebSocket(wsUrl);

        socket.onopen = () => {
          if (isActive) {
            setConnection("LIVE");
          }
        };

        socket.onmessage = (event) => {
          try {
            const message = JSON.parse(event.data);

            if (message.type !== "ball" || !message.ball) {
              return;
            }

            const ball = message.ball;

            if (ball.seq <= lastSeq.current) {
              return;
            }

            lastSeq.current = ball.seq;

            setBalls((previous) =>
              [ball, ...previous].slice(0, 20)
            );

            loadMatch();
          } catch (err) {
            console.error("Invalid WebSocket message:", err);
          }
        };

        socket.onclose = () => {
          if (isActive) {
            setConnection("Reconnecting...");

            reconnectTimer = setTimeout(() => {
              connectWebSocket();
            }, 3000);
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

          reconnectTimer = setTimeout(
            connectWebSocket,
            3000
          );
        }
      }
    }

    loadMatch();
    connectWebSocket();

    refreshTimer = setInterval(loadMatch, 3000);

    return () => {
      isActive = false;

      clearTimeout(reconnectTimer);
      clearInterval(refreshTimer);

      if (socket) {
        socket.onclose = null;
        socket.close();
      }
    };
  }, [user]);

  const selectedInningsBalls =
    match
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
        "/api/matches/demo/predictions",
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
          data.message || data.error || "Prediction submission failed."
        );
      }

      setPredictionMessage(
        data.message || "Prediction submitted successfully!"
      );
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
          <h2>
            {page === "login"
              ? "Welcome Back"
              : "Create Account"}
          </h2>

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

            {error && (
              <p className="error-message">{error}</p>
            )}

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
                setPage(
                  page === "login" ? "signup" : "login"
                );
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
          {connection}
        </div>

        <h2>India vs Australia</h2>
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

        <section className="predictions">
          <h3>🎯 Over Runs Prediction</h3>
          <p>Predict the total runs in an upcoming over.</p>

          <form onSubmit={submitPrediction}>
            <label htmlFor="prediction-innings">
              Innings
            </label>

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

            <label htmlFor="prediction-over">
              Over number
            </label>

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

            <label htmlFor="prediction-bucket">
              Runs prediction
            </label>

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
              <p className="success-message">
                {predictionMessage}
              </p>
            )}

            {predictionError && (
              <p className="error-message">
                {predictionError}
              </p>
            )}

            <button
              type="submit"
              disabled={predictionLoading || !match}
            >
              {predictionLoading
                ? "Submitting..."
                : "Submit Prediction"}
            </button>
          </form>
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
