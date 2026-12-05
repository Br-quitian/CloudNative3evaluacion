import {
  createContext,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from "react";

import { manager, logout } from "../config/oidc";
import { api, errorText } from "../api/client";
import type { User } from "oidc-client-ts";

const Context = createContext({
  connected: false,
  loading: true,
  roles: [] as string[],
  accessToken: "",
  error: "",
  login: async () => {},
  disconnect: async () => {},
});

export const useSession = () => useContext(Context);

let callback: Promise<User> | undefined;

export function SessionProvider({
  children,
}: {
  children: ReactNode;
}) {
  const [connected, setConnected] = useState(false);
  const [loading, setLoading] = useState(true);
  const [roles, setRoles] = useState<string[]>([]);
  const [accessToken, setAccessToken] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;

    // Limpiar la sesión cuando expire el token.
    function expired() {
      if (active) {
        setConnected(false);
        setRoles([]);
        setAccessToken("");
        setError("Sesión vencida. Inicia sesión nuevamente.");
      }
    }

    // Actualizar el token si Cognito renueva la sesión.
    function userLoaded(user: User) {
      if (active && !user.expired) {
        setAccessToken(user.access_token);
      }
    }

    async function init() {
      if (!manager) {
        setLoading(false);
        return;
      }

      try {
        // Procesar callback de autenticación de Cognito.
        if (location.pathname === "/auth/callback") {
          callback ??= manager.signinRedirectCallback();

          await callback;

          history.replaceState({}, "", "/");
        }

        // Obtener usuario autenticado.
        const user = await manager.getUser();

        if (user && !user.expired) {
          const session = await api<{ roles: string[] }>(
            "transactions",
            "/session",
          );

          if (active) {
            setConnected(true);
            setRoles(session.roles);
            setAccessToken(user.access_token);
            setError("");
          }
        }
      } catch (e) {
        if (active) {
          setConnected(false);
          setRoles([]);
          setAccessToken("");
          setError(errorText(e));
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }

    void init();

    // Eventos de autenticación.
    manager?.events.addAccessTokenExpired(expired);
    manager?.events.addUserLoaded(userLoaded);

    window.addEventListener("session-expired", expired);

    return () => {
      active = false;

      manager?.events.removeAccessTokenExpired(expired);
      manager?.events.removeUserLoaded(userLoaded);

      window.removeEventListener("session-expired", expired);
    };
  }, []);

  // Iniciar sesión con Cognito.
  async function login() {
    try {
      setError("");
      await manager?.signinRedirect();
    } catch (e) {
      setError(errorText(e));
    }
  }

  // Cerrar sesión y limpiar el token.
  async function disconnect() {
    try {
      setConnected(false);
      setRoles([]);
      setAccessToken("");
      setError("");

      await logout();
    } catch (e) {
      setError(errorText(e));
    }
  }

  return (
    <Context.Provider
      value={{
        connected,
        loading,
        roles,
        accessToken,
        error,
        login,
        disconnect,
      }}
    >
      {children}
    </Context.Provider>
  );
}