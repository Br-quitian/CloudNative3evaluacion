import { useState, type FormEvent } from "react";
import { api, errorText } from "../api/client";
import { useRead } from "../hooks/useRead";
interface Resources {
  queues: {
    name: string;
    messages?: number;
    consumers?: number;
    type?: string;
  }[];
  exchanges: { name: string; type: string }[];
  bindings: {
    source: string;
    destination: string;
    destination_type: string;
    routing_key: string;
    properties_key: string;
  }[];
}
export default function Rabbit() {
  const read = useRead<Resources>("rabbit", "/resources"),
    [queue, setQueue] = useState("tx.lab.demo"),
    [exchange, setExchange] = useState("tx.lab.events"),
    [type, setType] = useState("direct"),
    [routing, setRouting] = useState("demo.created"),
    [error, setError] = useState(""),
    [notice, setNotice] = useState(""),
    [busy, setBusy] = useState(false);
  async function operate(path: string, method: string, body?: unknown) {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await api("rabbit", path, {
        method,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
      setNotice("Operación confirmada.");
    } catch (e) {
      setError(errorText(e));
    } finally {
      setBusy(false);
      read.reload();
    }
  }
  function submit(e: FormEvent, kind: string) {
    e.preventDefault();
    void operate(
      `/${kind}`,
      "POST",
      kind === "queues"
        ? { name: queue }
        : kind === "exchanges"
          ? { name: exchange, type }
          : { exchange, queue, routingKey: routing },
    );
  }
  return (
    <>
      <p className="eyebrow">ADMINISTRACIÓN</p>
      <h1>RabbitMQ</h1>
      <p>
        Colas, exchanges y bindings. Los recursos de práctica usan el prefijo{" "}
        <code>tx.lab.*</code>.
      </p>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {read.error && <p className="error">{read.error}</p>}
      {notice && <p className="success">{notice}</p>}
      <div className="admin-grid">
        <section className="card">
          <h2>Crear cola</h2>
          <form onSubmit={(e) => submit(e, "queues")}>
            <label>
              Nombre
              <input
                required
                pattern="tx\.lab\..+"
                value={queue}
                onChange={(e) => setQueue(e.target.value)}
              />
            </label>
            <p className="hint">Cola durable de tipo quorum.</p>
            <button disabled={busy}>Crear cola</button>
          </form>
        </section>
        <section className="card">
          <h2>Crear exchange</h2>
          <form onSubmit={(e) => submit(e, "exchanges")}>
            <label>
              Nombre
              <input
                required
                pattern="tx\.lab\..+"
                value={exchange}
                onChange={(e) => setExchange(e.target.value)}
              />
            </label>
            <label>
              Tipo
              <select value={type} onChange={(e) => setType(e.target.value)}>
                <option>direct</option>
                <option>topic</option>
                <option>fanout</option>
              </select>
            </label>
            <button disabled={busy}>Crear exchange</button>
          </form>
        </section>
        <section className="card">
          <h2>Crear binding</h2>
          <form onSubmit={(e) => submit(e, "bindings")}>
            <p>
              Exchange: <b>{exchange}</b>
              <br />
              Cola: <b>{queue}</b>
            </p>
            <label>
              Routing key
              <input
                maxLength={200}
                value={routing}
                onChange={(e) => setRouting(e.target.value)}
              />
            </label>
            <button disabled={busy}>Vincular</button>
          </form>
        </section>
      </div>
      <section className="card">
        <div className="section-heading">
          <h2>Colas</h2>
          <button className="secondary" onClick={read.reload}>
            Actualizar
          </button>
        </div>
        {read.loading && <p>Cargando…</p>}
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Nombre</th>
                <th>Tipo</th>
                <th>Mensajes</th>
                <th>Consumidores</th>
                <th>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {read.data?.queues.map((q) => (
                <tr key={q.name}>
                  <td>{q.name}</td>
                  <td>{q.type}</td>
                  <td>{q.messages ?? "—"}</td>
                  <td>{q.consumers ?? "—"}</td>
                  <td>
                    {q.name.startsWith("tx.lab.") && (
                      <button
                        disabled={busy}
                        className="danger"
                        onClick={() => {
                          if (
                            confirm(`Eliminar cola ${q.name} y sus mensajes?`)
                          )
                            void operate(
                              `/queues/${encodeURIComponent(q.name)}`,
                              "DELETE",
                            );
                        }}
                      >
                        Eliminar
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
      <section className="card">
        <h2>Exchanges</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Nombre</th>
                <th>Tipo</th>
                <th>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {read.data?.exchanges
                .filter((x) => x.name.startsWith("tx."))
                .map((x) => (
                  <tr key={x.name}>
                    <td>{x.name}</td>
                    <td>{x.type}</td>
                    <td>
                      {x.name.startsWith("tx.lab.") && (
                        <button
                          disabled={busy}
                          className="danger"
                          onClick={() => {
                            if (confirm(`Eliminar exchange ${x.name}?`))
                              void operate(
                                `/exchanges/${encodeURIComponent(x.name)}`,
                                "DELETE",
                              );
                          }}
                        >
                          Eliminar
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
      </section>
      <section className="card">
        <h2>Bindings</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Exchange</th>
                <th>Cola</th>
                <th>Routing key</th>
                <th>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {read.data?.bindings
                .filter(
                  (b) =>
                    b.source.startsWith("tx.") &&
                    b.destination_type === "queue",
                )
                .map((b) => (
                  <tr key={`${b.source}:${b.destination}:${b.properties_key}`}>
                    <td>{b.source}</td>
                    <td>{b.destination}</td>
                    <td>{b.routing_key}</td>
                    <td>
                      {b.source.startsWith("tx.lab.") &&
                        b.destination.startsWith("tx.lab.") && (
                          <button
                            disabled={busy}
                            className="danger"
                            onClick={() => {
                              if (confirm("Eliminar este binding?"))
                                void operate(
                                  `/bindings?${new URLSearchParams({ exchange: b.source, queue: b.destination, propertiesKey: b.properties_key })}`,
                                  "DELETE",
                                );
                            }}
                          >
                            Eliminar
                          </button>
                        )}
                    </td>
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
