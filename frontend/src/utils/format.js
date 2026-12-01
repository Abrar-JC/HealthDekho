// Small helpers to display values nicely.

// 72000 -> "₹72,000.00"
export function formatCurrency(value) {
  if (value === null || value === undefined) return '-';
  return '₹' + Number(value).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

// "2026-01-01" -> "01 Jan 2026"
export function formatDate(isoDate) {
  if (!isoDate) return '-';
  const date = new Date(isoDate + 'T00:00:00');
  return date.toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });
}

// "HALF_YEARLY" -> "Half Yearly"
export function formatEnum(value) {
  if (!value) return '-';
  return value
    .toLowerCase()
    .split('_')
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(' ');
}

// Today's date as "YYYY-MM-DD" (local time), used for date inputs.
export function todayIso() {
  const now = new Date();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${now.getFullYear()}-${month}-${day}`;
}

// Bootstrap badge colour for a status
export function statusColor(status) {
  switch (status) {
    case 'PAID':
    case 'FULLY_PAID':
    case 'ACTIVE':
    case 'HIGH':
      return 'success';
    case 'PARTIALLY_PAID':
    case 'MEDIUM':
      return 'warning';
    case 'OVERDUE':
    case 'LAPSED':
    case 'LOW':
      return 'danger';
    default:
      return 'secondary';
  }
}

// A new random id (UUID) for one payment attempt, so a retried request is not paid twice.
// crypto.randomUUID needs HTTPS or localhost; the fallback covers plain-HTTP test servers.
export function newRequestId() {
  if (window.crypto?.randomUUID) {
    return window.crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replace(/x/g, () => Math.floor(Math.random() * 16).toString(16));
}
