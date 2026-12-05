import { UserManager, WebStorageStateStore } from "oidc-client-ts";
const issuer = import.meta.env.VITE_COGNITO_ISSUER as string | undefined;
const client = import.meta.env.VITE_COGNITO_CLIENT_ID as string | undefined;
export const domain = (
  import.meta.env.VITE_COGNITO_DOMAIN as string | undefined
)?.replace(/\/$/, "");
export const configured = !!issuer && !!client && !!domain;
export const manager = configured
  ? new UserManager({
      authority: issuer!,
      client_id: client!,
      redirect_uri: `${location.origin}/auth/callback`,
      response_type: "code",
      scope: "openid email profile",
      automaticSilentRenew: false,
      revokeTokenTypes: ["refresh_token"],
      loadUserInfo: false,
      userStore: new WebStorageStateStore({ store: sessionStorage }),
      stateStore: new WebStorageStateStore({ store: sessionStorage }),
    })
  : null;
export async function logout() {
  if (!manager) return;
  try {
    await manager.revokeTokens(["refresh_token"]);
  } catch {
    /* Cerrar sesión local incluso si falla la revocación. */
  }
  await manager.removeUser();
  const url = new URL(`${domain}/logout`);
  url.searchParams.set("client_id", client!);
  url.searchParams.set("logout_uri", `${location.origin}/`);
  location.assign(url.toString());
}
