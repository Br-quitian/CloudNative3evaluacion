import { useState } from "react";
import { NavLink, Outlet } from "react-router-dom";
import { useSession } from "../context/Session";
export default function Layout() {
  const session = useSession(),
    [open, setOpen] = useState(false);
  return (
    <div className="shell">
      <a className="skip" href="#main">
        Saltar al contenido
      </a>
      <aside className={open ? "open" : ""}>
        <div className="brand">
          <span>t.</span>
          <div>
            Transacción<small>CONSOLA DE MENSAJERÍA</small>
          </div>
        </div>
        <p className="nav-label">OPERACIÓN</p>
        <nav>
          <NavLink to="/" end onClick={() => setOpen(false)}>
            Transacciones
          </NavLink>
          {session.roles.includes("ROLE_ADMIN") && (
            <>
              <p className="nav-label">ADMINISTRACIÓN</p>
              <NavLink to="/kafka" onClick={() => setOpen(false)}>
                Kafka
              </NavLink>
              <NavLink to="/rabbit" onClick={() => setOpen(false)}>
                RabbitMQ
              </NavLink>
            </>
          )}
        </nav>
        <div className="sidebar-footer">
          <span className="dot" /> Sesión autenticada
          <small>{session.roles.join(" · ").replaceAll("ROLE_", "")}</small>
        </div>
      </aside>
      <div className="main-wrap">
        <header>
          <button
            className="menu"
            onClick={() => setOpen(!open)}
            aria-label="Abrir navegación"
          >
            ☰
          </button>
          <span>Workspace / Transacción</span>
          <button
            className="secondary"
            onClick={() => void session.disconnect()}
          >
            Cerrar sesión
          </button>
        </header>
        <main id="main">
          <Outlet />
        </main>
        <footer>Laboratorio de transacciones · Kafka + RabbitMQ</footer>
      </div>
    </div>
  );
}
