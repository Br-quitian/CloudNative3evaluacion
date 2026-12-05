import { useState, type FormEvent } from "react";
import { api, errorText } from "../api/client";
import { useRead } from "../hooks/useRead";
interface Topic {
  name: string;
  partitions: number;
  replicationFactor: number;
  editable: boolean;
}
export default function Kafka() {
  const topics = useRead<Topic[]>("kafka", "/topics"),
    brokers = useRead<{ id: number; host: string; port: number }[]>(
      "kafka",
      "/brokers",
    );
  const [name, setName] = useState("tx.lab.demo"),
    [partitions, setPartitions] = useState(3),
    [replicas, setReplicas] = useState(3),
    [config, setConfig] = useState('{"retention.ms":"86400000"}');
  const [error, setError] = useState(""),
    [notice, setNotice] = useState(""),
    [busy, setBusy] = useState(false),
    [selected, setSelected] = useState(""),
    [resetKey, setResetKey] = useState("retention.ms");
  async function operate(action: () => Promise<unknown>) {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await action();
      setNotice("Operación confirmada.");
    } catch (e) {
      setError(errorText(e));
    } finally {
      topics.reload();
      setBusy(false);
    }
  }
  async function create(e: FormEvent) {
    e.preventDefault();
    await operate(() =>
      api("kafka", "/topics", {
        method: "POST",
        body: JSON.stringify({
          name,
          partitions,
          replicationFactor: replicas,
          configs: JSON.parse(config),
        }),
      }),
    );
  }
  async function inspect(t: Topic) {
    setError("");
    try {
      const values = await api<Record<string, string>>(
        "kafka",
        `/topics/${encodeURIComponent(t.name)}/configs`,
      );
      setSelected(t.name);
      setPartitions(t.partitions);
      setConfig(
        JSON.stringify(
          Object.fromEntries(
            Object.entries(values).filter(([k]) =>
              [
                "retention.ms",
                "cleanup.policy",
                "min.insync.replicas",
              ].includes(k),
            ),
          ),
          null,
          2,
        ),
      );
    } catch (e) {
      setError(errorText(e));
    }
  }
  return (
    <>
      <p className="eyebrow">ADMINISTRACIÓN</p>
      <h1>Kafka</h1>
      <p>
        Consulta brokers y administra tópicos del espacio <code>tx.lab.*</code>.
      </p>
      <div className="stats">
        {brokers.data?.map((b) => (
          <article key={b.id}>
            <span>Broker {b.id}</span>
            <strong>{b.host}</strong>
            <small>Puerto {b.port}</small>
          </article>
        ))}
      </div>
      {brokers.error && <p className="error">{brokers.error}</p>}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {notice && <p className="success">{notice}</p>}
      <section className="card">
        <h2>{selected ? `Editar ${selected}` : "Crear tópico"}</h2>
        <form
          onSubmit={
            selected
              ? (e) => {
                  e.preventDefault();
                  void operate(() =>
                    api("kafka", `/topics/${encodeURIComponent(selected)}`, {
                      method: "PATCH",
                      body: JSON.stringify({
                        partitions,
                        configs: JSON.parse(config),
                      }),
                    }),
                  );
                }
              : create
          }
        >
          <div className="form-grid">
            {!selected && (
              <label>
                Nombre
                <input
                  required
                  pattern="tx\.lab\..+"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                />
              </label>
            )}
            <label>
              Particiones
              <input
                type="number"
                min={1}
                max={48}
                required
                value={partitions}
                onChange={(e) => setPartitions(Number(e.target.value))}
              />
            </label>
            {!selected && (
              <label>
                Réplicas
                <input
                  type="number"
                  min={1}
                  max={3}
                  required
                  value={replicas}
                  onChange={(e) => setReplicas(Number(e.target.value))}
                />
              </label>
            )}
          </div>
          <label>
            Configuraciones (JSON: valores de texto)
            <textarea
              required
              rows={5}
              value={config}
              onChange={(e) => setConfig(e.target.value)}
            />
          </label>
          <div className="actions">
            <button disabled={busy}>
              {selected ? "Guardar cambios" : "Crear tópico"}
            </button>
            {selected && (
              <button
                type="button"
                className="secondary"
                onClick={() => setSelected("")}
              >
                Volver a crear
              </button>
            )}
          </div>
        </form>
        {selected && (
          <div className="actions">
            <label>
              Restablecer configuración
              <select
                value={resetKey}
                onChange={(e) => setResetKey(e.target.value)}
              >
                {[
                  "retention.ms",
                  "retention.bytes",
                  "cleanup.policy",
                  "min.insync.replicas",
                  "segment.ms",
                  "segment.bytes",
                ].map((k) => (
                  <option key={k}>{k}</option>
                ))}
              </select>
            </label>
            <button
              disabled={busy}
              className="secondary"
              onClick={() =>
                void operate(() =>
                  api(
                    "kafka",
                    `/topics/${encodeURIComponent(selected)}/configs/${encodeURIComponent(resetKey)}`,
                    { method: "DELETE" },
                  ),
                )
              }
            >
              Eliminar override
            </button>
          </div>
        )}
      </section>
      <section className="card">
        <div className="section-heading">
          <h2>Tópicos</h2>
          <button className="secondary" onClick={topics.reload}>
            Actualizar
          </button>
        </div>
        {topics.error && <p className="error">{topics.error}</p>}
        {topics.loading && <p>Cargando…</p>}
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Nombre</th>
                <th>Particiones</th>
                <th>Réplicas</th>
                <th>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {topics.data?.map((t) => (
                <tr key={t.name}>
                  <td>{t.name}</td>
                  <td>{t.partitions}</td>
                  <td>{t.replicationFactor}</td>
                  <td>
                    {t.editable ? (
                      <div className="actions">
                        <button
                          disabled={busy}
                          className="secondary"
                          onClick={() => void inspect(t)}
                        >
                          Editar
                        </button>
                        <button
                          disabled={busy}
                          className="danger"
                          onClick={() => {
                            if (confirm(`Eliminar ${t.name} y sus mensajes?`))
                              void operate(() =>
                                api(
                                  "kafka",
                                  `/topics/${encodeURIComponent(t.name)}`,
                                  { method: "DELETE" },
                                ),
                              );
                          }}
                        >
                          Eliminar
                        </button>
                      </div>
                    ) : (
                      "Recurso de aplicación"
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
