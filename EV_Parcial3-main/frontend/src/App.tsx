import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import { configured } from "./config/oidc";
import { useSession } from "./context/Session";

import Layout from "./components/Layout";
import Transactions from "./pages/Transactions";
import TransactionDetail from "./pages/TransactionDetail";
import Kafka from "./pages/Kafka";
import Rabbit from "./pages/Rabbit";
import LoadTest from "./components/LoadTest";

export default function App() {
  const session = useSession();

  if (session.loading)
    return (
      <div className="login">
        <p>Comprobando sesión…</p>
      </div>
    );

  if (!session.connected)
    return (
      <div className="login">
        <div className="login-card">
          <span className="login-mark">t.</span>

          <p className="eyebrow">CONSOLA DE MENSAJERÍA</p>

          <h1>
            Todo el recorrido.
            <br />
            Una sola vista.
          </h1>

          <p>
            Registra transacciones y sigue su publicación y consumo en Kafka y
            RabbitMQ.
          </p>

          {!configured && (
            <p className="error">
              Configura las variables VITE_COGNITO_* indicadas en el README y
              vuelve a compilar el frontend.
            </p>
          )}

          {session.error && (
            <p className="error" role="alert">
              {session.error}
            </p>
          )}

          <button
            disabled={!configured}
            onClick={() => void session.login()}
          >
            Iniciar sesión con Cognito →
          </button>
        </div>
      </div>
    );

  const admin = session.roles.includes("ROLE_ADMIN");

  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>

          <Route index element={<Transactions />} />

          <Route
            path="transactions/:id"
            element={<TransactionDetail />}
          />

          {/* KAFKA + TEST DE RENDIMIENTO */}
          <Route
            path="kafka"
            element={
              admin ? (
                <>
                  <Kafka />

                  <LoadTest accessToken={session.accessToken} />
                </>
              ) : (
                <Navigate to="/" replace />
              )
            }
          />

          {/* RABBITMQ */}
          <Route
            path="rabbit"
            element={
              admin ? <Rabbit /> : <Navigate to="/" replace />
            }
          />

          <Route
            path="*"
            element={<Navigate to="/" replace />}
          />

        </Route>
      </Routes>
    </BrowserRouter>
  );
}