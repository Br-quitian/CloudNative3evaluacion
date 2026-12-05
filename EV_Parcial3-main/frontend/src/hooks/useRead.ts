import { useEffect, useState } from "react";
import { api, errorText, type Service } from "../api/client";
export function useRead<T>(service: Service, path: string, interval = 0) {
  const [data, setData] = useState<T>(),
    [error, setError] = useState(""),
    [loading, setLoading] = useState(true),
    [revision, setRevision] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    setData(undefined);
    setLoading(true);
    async function run() {
      try {
        const result = await api<T>(service, path, {
          signal: controller.signal,
        });
        if (!controller.signal.aborted) {
          setData(result);
          setError("");
        }
      } catch (e) {
        if (!controller.signal.aborted) setError(errorText(e));
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          if (interval) timer = setTimeout(run, interval);
        }
      }
    }
    void run();
    return () => {
      controller.abort();
      clearTimeout(timer);
    };
  }, [service, path, interval, revision]);
  return { data, error, loading, reload: () => setRevision((n) => n + 1) };
}
