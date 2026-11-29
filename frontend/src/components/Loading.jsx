// Loading indicator shown while waiting for the API.
export default function Loading({ text = 'Loading...' }) {
  return (
    <div className="text-center my-4">
      <div className="spinner-border text-primary" role="status" />
      <div className="mt-2 text-muted">{text}</div>
    </div>
  );
}
