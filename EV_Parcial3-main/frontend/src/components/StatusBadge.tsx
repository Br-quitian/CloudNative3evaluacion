const labels: Record<string, string> = {
  PENDING: "Pendiente de envío",
  QUEUED: "Publicado",
  PROCESSED: "Procesado",
};
export default function StatusBadge({ status }: { status: string }) {
  return (
    <span className={`badge ${status.toLowerCase()}`}>
      <i />
      {labels[status] ?? status}
    </span>
  );
}
