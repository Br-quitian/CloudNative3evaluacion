import { Link, useParams } from "react-router-dom";
import { useRead } from "../hooks/useRead";
import type { Transaction } from "../api/client";
import StatusBadge from "../components/StatusBadge";
export default function TransactionDetail() {
  const { id } = useParams();
  const read = useRead<Transaction>(
    "transactions",
    `/transacciones/${encodeURIComponent(id ?? "")}`,
    5000,
  );
  return (
    <>
      <Link to="/">← Volver a transacciones</Link>
      <h1>Detalle de transacción</h1>
      {read.error && (
        <p role="alert" className="error">
          {read.error}
        </p>
      )}
      {read.loading && <p>Cargando…</p>}
      {read.data && (
        <section className="card">
          <StatusBadge status={read.data.status} />
          <dl>
            {Object.entries(read.data).map(([key, value]) => (
              <div key={key}>
                <dt>{key}</dt>
                <dd>
                  {typeof value === "boolean"
                    ? value
                      ? "Sí"
                      : "No"
                    : String(value ?? "—")}
                </dd>
              </div>
            ))}
          </dl>
        </section>
      )}
    </>
  );
}
