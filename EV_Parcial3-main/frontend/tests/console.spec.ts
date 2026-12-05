import { test, expect, type Page } from "@playwright/test";
const tx = {
  id: "10000000-0000-0000-0000-000000000001",
  usuario: "demo",
  monto: "12000.00",
  origen: "APP",
  createdAt: "2026-12-01T00:00:00Z",
  status: "PROCESSED",
  kafkaPublished: true,
  rabbitPublished: true,
  kafkaConsumed: true,
  rabbitConsumed: true,
  attempts: 0,
  lastError: null,
};
async function session(page: Page, roles = ["ROLE_ADMIN"]) {
  await page.addInitScript(() =>
    sessionStorage.setItem(
      "oidc.user:https://cognito.test/pool:test-client",
      JSON.stringify({
        access_token: "test-access",
        token_type: "Bearer",
        expires_at: Math.floor(Date.now() / 1000) + 3600,
        profile: { sub: "test-user" },
      }),
    ),
  );
  await page.route("**/api/session", (route) =>
    route.fulfill({ json: { subject: "test-user", roles } }),
  );
  await page.route("**/api/transacciones?*", (route) =>
    route.fulfill({ json: { items: [tx], page: 0, total: 1, hasNext: false } }),
  );
}
test("login visible without a session", async ({ page }) => {
  await page.goto("/");
  await expect(
    page.getByRole("button", { name: /Iniciar sesión/ }),
  ).toBeVisible();
});
test("shows transactions and detail", async ({ page }) => {
  await session(page);
  await page.route(`**/api/transacciones/${tx.id}`, (route) =>
    route.fulfill({ json: tx }),
  );
  await page.goto("/");
  await expect(page.getByText("Procesado", { exact: true })).toBeVisible();
  await page.getByRole("link", { name: "demo", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Detalle de transacción" }),
  ).toBeVisible();
  await expect(page.getByText(tx.id, { exact: true })).toBeVisible();
});
test("sends bearer and idempotency key and reuses it on uncertain result", async ({
  page,
}) => {
  await session(page, ["ROLE_USER"]);
  const keys: string[] = [];
  await page.route("**/api/transacciones", async (route) => {
    const req = route.request();
    expect(req.headers().authorization).toBe("Bearer test-access");
    keys.push(req.headers()["idempotency-key"]);
    if (keys.length === 1)
      await route.fulfill({ status: 503, json: { detail: "No confirmado" } });
    else await route.fulfill({ status: 202, json: tx });
  });
  await page.goto("/");
  await page.getByLabel("Usuario de la transacción").fill("demo");
  await page.getByLabel("Monto", { exact: true }).fill("12000");
  await page.getByRole("button", { name: "Registrar transacción" }).click();
  await expect(page.getByRole("alert")).toHaveText("No confirmado");
  await page
    .getByRole("button", { name: "Reintentar misma solicitud" })
    .click();
  await expect(page.getByRole("status")).toContainText(
    "Transacción registrada",
  );
  expect(keys.length).toBe(2);
  expect(keys[0]).toBeTruthy();
  expect(keys[0]).toBe(keys[1]);
});
test("reader cannot see create or administration controls", async ({
  page,
}) => {
  await session(page, ["ROLE_READER"]);
  await page.goto("/");
  await expect(
    page.getByRole("heading", { name: "Actividad reciente" }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "Registrar transacción" }),
  ).toHaveCount(0);
  await expect(
    page.getByRole("link", { name: "Kafka", exact: true }),
  ).toHaveCount(0);
});
test("kafka topic create and configuration update", async ({ page }) => {
  await session(page);
  await page.route("**/kafka-api/api/admin/kafka/brokers", (r) =>
    r.fulfill({ json: [{ id: 1, host: "kafka1", port: 9092 }] }),
  );
  await page.route("**/kafka-api/api/admin/kafka/topics", (r) =>
    r.request().method() === "GET"
      ? r.fulfill({
          json: [
            {
              name: "tx.lab.demo",
              partitions: 3,
              replicationFactor: 3,
              editable: true,
            },
          ],
        })
      : r.fulfill({ status: 201, json: { name: "tx.lab.demo" } }),
  );
  await page.route("**/topics/tx.lab.demo/configs", (r) =>
    r.fulfill({ json: { "retention.ms": "86400000" } }),
  );
  await page.route("**/topics/tx.lab.demo", (r) => {
    expect(r.request().method()).toBe("PATCH");
    return r.fulfill({ json: { status: "updated" } });
  });
  await page.goto("/kafka");
  await page.getByRole("button", { name: "Crear tópico", exact: true }).click();
  await expect(page.getByText("Operación confirmada.")).toBeVisible();
  await page.getByRole("button", { name: "Editar", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Editar tx.lab.demo" }),
  ).toBeVisible();
  await page.getByLabel("Particiones", { exact: true }).fill("4");
  await page.getByRole("button", { name: "Guardar cambios" }).click();
  await expect(page.getByText("Operación confirmada.")).toBeVisible();
});
test("rabbit resource view and queue creation", async ({ page }) => {
  await session(page);
  await page.route("**/rabbit-api/api/admin/rabbit/resources", (r) =>
    r.fulfill({
      json: {
        queues: [
          {
            name: "tx.transactions.dlq",
            messages: 1,
            type: "quorum",
            consumers: 0,
          },
        ],
        exchanges: [],
        bindings: [],
      },
    }),
  );
  await page.route("**/rabbit-api/api/admin/rabbit/queues", (r) =>
    r.fulfill({ status: 201, json: { name: "tx.lab.demo" } }),
  );
  await page.goto("/rabbit");
  await expect(
    page.getByRole("cell", { name: "tx.transactions.dlq", exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "Crear cola", exact: true }).click();
  await expect(page.getByText("Operación confirmada.")).toBeVisible();
});
test("mobile navigation and viewport", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await session(page);
  await page.goto("/");
  await expect(
    page.getByRole("heading", { name: "Transacciones", exact: true }),
  ).toBeVisible();
  await page.getByRole("button", { name: "Abrir navegación" }).click();
  await expect(
    page.getByRole("link", { name: "RabbitMQ", exact: true }),
  ).toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBe(true);
});
