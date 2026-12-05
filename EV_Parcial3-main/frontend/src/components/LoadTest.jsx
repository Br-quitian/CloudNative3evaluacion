import { useState } from "react";

export default function LoadTest({ accessToken }) {

    const [loading, setLoading] = useState(false);
    const [result, setResult] = useState(null);
    const [error, setError] = useState("");

    const startTest = async () => {

        setLoading(true);
        setResult(null);
        setError("");

        try {

            const response = await fetch(
                "/apit/start?count=10000",
                {
                    method: "POST",
                    headers: accessToken
                        ? {
                            Authorization: `Bearer ${accessToken}`
                          }
                        : {}
                }
            );

            if (!response.ok) {
                throw new Error(`HTTP ${response.status}`);
            }

            setResult(await response.json());

        } catch (err) {

            setError(err.message);

        } finally {

            setLoading(false);
        }
    };

    return (
        <section>

            <h2>Kafka - Test de rendimiento</h2>

            <button
                onClick={startTest}
                disabled={loading}
            >
                {loading
                    ? "Enviando transacciones..."
                    : "Enviar 10.000 transacciones"}
            </button>

            {error && <p>Error: {error}</p>}

            {result && (
                <div>
                    <p>Solicitadas: {result.solicitadas}</p>

                    <p>Confirmadas: {result.confirmadas}</p>

                    <p>Fallidas: {result.fallidas}</p>

                    <p>
                        Encolado:
                        {result.tiempoEncoladoMs.toFixed(2)} ms
                    </p>

                    <p>
                        Tiempo total:
                        {result.tiempoTotalMs.toFixed(2)} ms
                    </p>

                    <p>
                        TPS:
                        {result.transaccionesPorSegundo.toFixed(2)}
                    </p>

                    <strong>
                        {result.objetivoCumplido
                            ? "Objetivo cumplido"
                            : "Objetivo no alcanzado"}
                    </strong>
                </div>
            )}

        </section>
    );
}