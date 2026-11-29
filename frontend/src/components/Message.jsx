// Success / error / info message box (Bootstrap alert). Shows nothing if text is empty.
export default function Message({ type = 'info', text, onClose }) {
  if (!text) return null;

  return (
    <div className={`alert alert-${type} d-flex justify-content-between align-items-center`} role="alert">
      <span>{text}</span>
      {onClose && <button type="button" className="btn-close" onClick={onClose} />}
    </div>
  );
}
