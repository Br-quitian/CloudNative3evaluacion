import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { api, errorText, ApiError, type Page } from "../api/client";
import { useRead } from "../hooks/useRead";
import { useSession } from "../context/Session";
import StatusBadge from "../components/StatusBadge";
export default function Transactions() {
  const [page, setPage] = useState(0),
    read = useRead<Page>("transactions", `/transacciones?page=${page}`, 5000),
    session = useSession();
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [notice, setNotice] = useState("");
  const [usuario, setUsuario] = useState(""),
    [monto, setMonto] = useState(""),
    [origen, setOrigen] = useState("WEB");
  const [request, setRequest] = useState<{ key: string; body: string }>();
  const canWrite = session.roles.some((r) =>
    ["ROLE_ADMIN", "ROLE_USER"].includes(r),
  );
  async function create(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError("");
    setNotice("");
    const body = JSON.stringify({ usuario, monto, origen });
    const pending = request ?? { key: crypto.randomUUID(), body };
    setRequest(pending);
    try {
      await api("transactions", "/transacciones", {
        method: "POST",
        headers: { "Idempotency-Key": pending.key },
        body: pending.body,
      });
      setRequest(undefined);
      setUsuario("");
      setMonto("");
      setNotice(
        "Transacción registrada. La publicación y el consumo se actualizarán automáticamente.",
      );
      read.reload();
    } catch (e) {
      setError(errorText(e));
      if (e instanceof ApiError && [400, 403].includes(e.status))
        setRequest(undefined);
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      <div className="page-heading">
        <div>
          <p className="eyebrow">OPERACIÓN</p>
          <h1>Transacciones</h1>
          <p>Publicación y seguimiento en ambos sistemas de mensajería.</p>
        </div>
        <button className="secondary" onClick={read.reload}>
          Actualizar
        </button>
      </div>
      <div className="stats">
        <article>
          <span>Transacciones visibles para tu cuenta</span>
          <strong>{read.data?.total ?? "—"}</strong>
        </article>
        <article>
          <span>Transporte</span>
          <strong>Kafka + RabbitMQ</strong>
        </article>
        <article>
          <span>Persistencia</span>
          <strong>PostgreSQL</strong>
        </article>
      </div>
      {canWrite && (
        <section className="card">
          <h2>Nueva transacción</h2>
          <form onSubmit={create} className="form-grid">
            <label>
              Usuario de la transacción
              <input
                required
                maxLength={100}
                value={usuario}
                disabled={!!request}
                onChange={(e) => setUsuario(e.target.value)}
              />
            </label>
            <label>
              Monto
              <input
                required
                type="number"
                min="0.01"
                max="999999999999.99"
                step="0.01"
                value={monto}
                disabled={!!request}
                onChange={(e) => setMonto(e.target.value)}
              />
            </label>
            <label>
              Origen
              <select
                value={origen}
                disabled={!!request}
                onChange={(e) => setOrigen(e.target.value)}
              >
                <option>WEB</option>
                <option>APP</option>
                <option>CAJERO</option>
              </select>
            </label>
            <button disabled={busy}>
              {busy
                ? "Registrando…"
                : request
                  ? "Reintentar misma solicitud"
                  : "Registrar transacción"}
            </button>
          </form>
          {request && (
            <p className="hint">
              Se conserva la misma solicitud para evitar duplicados. Verifica el
              listado y reintenta si no se confirmó.
            </p>
          )}
          {error && (
            <p role="alert" className="error">
              {error}
            </p>
          )}
          {notice && (
            <p role="status" className="success">
              {notice}
            </p>
          )}
        </section>
      )}
      <section className="card">
        <h2>Actividad reciente</h2>
        {read.error && (
          <p className="error" role="alert">
            {read.error}
          </p>
        )}
        {read.loading && <p>Cargando transacciones…</p>}
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Usuario / ID</th>
                <th>Monto</th>
                <th>Origen</th>
                <th>Estado</th>
                <th>Kafka</th>
                <th>RabbitMQ</th>
              </tr>
            </thead>
            <tbody>
              {read.data?.items.map((t) => (
                <tr key={t.id}>
                  <td>
                    <Link to={`/transactions/${t.id}`}>{t.usuario}</Link>
                    <small>{t.id.slice(0, 8)}</small>
                  </td>
                  <td>{t.monto}</td>
                  <td>{t.origen}</td>
                  <td>
                    <StatusBadge status={t.status} />
                  </td>
                  <td>
                    {t.kafkaConsumed
                      ? "Consumido"
                      : t.kafkaPublished
                        ? "Publicado"
                        : "Pendiente"}
                  </td>
                  <td>
                    {t.rabbitConsumed
                      ? "Consumido"
                      : t.rabbitPublished
                        ? "Publicado"
                        : "Pendiente"}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {read.data?.items.length === 0 && (
          <p className="empty">
            Todavía no hay transacciones. Registra la primera para seguir su
            recorrido.
          </p>
        )}
        <div className="pagination">
          <button
            className="secondary"
            disabled={page === 0}
            onClick={() => setPage(page - 1)}
          >
            Anterior
          </button>
          <span>Página {page + 1}</span>
          <button
            className="secondary"
            disabled={!read.data?.hasNext}
            onClick={() => setPage(page + 1)}
          >
            Siguiente
          </button>
        </div>
      </section>
    </>
  );
}
