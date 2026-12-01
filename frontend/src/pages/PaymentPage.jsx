import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import api, { getErrorMessage } from '../api/axiosClient';
import Loading from '../components/Loading';
import Message from '../components/Message';
import { formatCurrency, formatDate, formatEnum, newRequestId, statusColor } from '../utils/format';

const PAYMENT_METHODS = ['UPI', 'CARD', 'NET_BANKING', 'CASH'];

// FR-4: Search a policy, view its premium schedule and pay installments
export default function PaymentPage() {
  const [searchParams] = useSearchParams();   // reads ?policy=HDK-... from the URL

  const [policyNumber, setPolicyNumber] = useState(searchParams.get('policy') || '');
  const [policy, setPolicy] = useState(null);

  const [selectedIds, setSelectedIds] = useState([]);
  const [amount, setAmount] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('UPI');

  const [loading, setLoading] = useState(false);
  const [paying, setPaying] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [receipts, setReceipts] = useState([]);
  const [history, setHistory] = useState([]);

  // Id of the payment attempt in progress. Kept when the result is unknown (network error / server error),
  // so clicking "Pay Now" again sends the SAME id and the backend does not charge twice.
  const [paymentRequestId, setPaymentRequestId] = useState(null);

  // If we came from the dashboard with ?policy=..., load it straight away
  useEffect(() => {
    const fromUrl = searchParams.get('policy');
    if (fromUrl) loadPolicy(fromUrl);
  }, []); // [] = run only once, when the page opens

  async function loadPolicy(number) {
    setLoading(true);
    setError('');
    setSuccess('');
    setReceipts([]);
    setSelectedIds([]);
    setPolicy(null);
    setHistory([]);
    setPaymentRequestId(null);
    try {
      const response = await api.get(`/policies/${encodeURIComponent(number.trim())}`);
      setPolicy(response.data);
      await loadHistory(response.data.policyNumber);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  // Payment history of the policy (newest first)
  async function loadHistory(number) {
    try {
      const response = await api.get('/payments', { params: { policyNumber: number } });
      setHistory(response.data);
    } catch (err) {
      setError(getErrorMessage(err));
    }
  }

  function handleSearch(event) {
    event.preventDefault();
    if (!policyNumber.trim()) {
      setError('Please enter a policy identifier.');
      return;
    }
    loadPolicy(policyNumber);
  }

  // Tick / untick one installment
  function toggleInstallment(id) {
    if (selectedIds.includes(id)) {
      setSelectedIds(selectedIds.filter((selected) => selected !== id));
    } else {
      setSelectedIds([...selectedIds, id]);
    }
    setPaymentRequestId(null); // a different selection is a new payment
  }

  // Total that will be paid for the ticked installments (full amounts, incl. penalty if late)
  const selectedTotal = policy
    ? policy.installments
        .filter((inst) => selectedIds.includes(inst.installmentId))
        .reduce((sum, inst) => sum + Number(inst.amountDueToday), 0)
    : 0;

  async function handlePay() {
    // Validation before calling the API (the backend checks again)
    if (selectedIds.length === 0) {
      setError('Please select at least one installment.');
      return;
    }
    if (amount && selectedIds.length > 1) {
      setError('A custom amount is allowed only when one installment is selected.');
      return;
    }
    if (amount && (Number(amount) <= 0 || Number(amount) > selectedTotal)) {
      setError(`Amount must be between 0 and ${formatCurrency(selectedTotal)}.`);
      return;
    }

    // Reuse the id of an attempt whose result is unknown, otherwise start a new attempt
    const requestId = paymentRequestId || newRequestId();
    setPaymentRequestId(requestId);

    setPaying(true);
    setError('');
    setSuccess('');
    try {
      const response = await api.post('/payments', {
        policyNumber: policy.policyNumber,
        installmentIds: selectedIds,
        amount: amount ? Number(amount) : null,   // null = pay in full
        paymentMethod,
        idempotencyKey: requestId,
      });
      setSuccess(response.data.message);   // also says so if this payment had already been processed
      setReceipts(response.data.receipts);
      setPolicy(response.data.policy);   // refresh the table with the new statuses
      setSelectedIds([]);
      setAmount('');
      setPaymentRequestId(null);
      await loadHistory(response.data.policy.policyNumber);
    } catch (err) {
      setError(getErrorMessage(err));
      // 4xx = the server rejected the payment, nothing was charged -> next click is a new attempt.
      // No response / 5xx = result unknown -> keep the id so a retry cannot pay twice.
      const status = err.response?.status;
      if (status && status < 500) {
        setPaymentRequestId(null);
      }
    } finally {
      setPaying(false);
    }
  }

  return (
    <>
      <h3 className="mb-3">Premium Payment</h3>

      {/* A. Policy search */}
      <form className="row g-2 mb-3" onSubmit={handleSearch}>
        <div className="col-md-4">
          <input className="form-control" placeholder="Policy Identifier (e.g. HDK-2026-1001)"
                 value={policyNumber} onChange={(e) => setPolicyNumber(e.target.value)} />
        </div>
        <div className="col-auto">
          <button className="btn btn-primary" type="submit">Search</button>
        </div>
      </form>

      <Message type="danger" text={error} onClose={() => setError('')} />
      <Message type="success" text={success} onClose={() => setSuccess('')} />
      {loading && <Loading text="Loading policy..." />}

      {receipts.length > 0 && <ReceiptTable receipts={receipts} />}

      {policy && (
        <>
          {/* Policy summary */}
          <div className="card mb-3">
            <div className="card-body">
              <div className="row">
                <Summary label="Policy Identifier" value={policy.policyNumber} />
                <Summary label="Customer Name" value={policy.customerName} />
                <Summary label="Policy Name" value={policy.policyName} />
                <Summary label="Policy Term" value={`${policy.policyTermYears} years`} />
                <Summary label="Start Date" value={formatDate(policy.policyStartDate)} />
                <Summary label="Maturity Date" value={formatDate(policy.policyMaturityDate)} />
                <Summary label="Total Premium Payable" value={formatCurrency(policy.totalPremiumPayable)} />
                <Summary label="Total Premium Paid" value={formatCurrency(policy.totalPremiumPaid)} />
                <Summary label="Remaining Premium" value={formatCurrency(policy.totalRemainingPremium)} />
                <Summary label="Payment Status"
                         value={<span className={`badge bg-${statusColor(policy.premiumPaymentStatus)}`}>{formatEnum(policy.premiumPaymentStatus)}</span>} />
              </div>
            </div>
          </div>

          {/* B. Payment schedule */}
          <h5>Premium Payment Schedule</h5>
          <p className="text-muted small">
            Pay installments in order (oldest first). Paying after the grace period adds a 10% late penalty
            on the premium still outstanding.
          </p>
          <div className="table-responsive" style={{ maxHeight: 450, overflowY: 'auto' }}>
            <table className="table table-sm table-bordered bg-white align-middle">
              <thead className="table-primary" style={{ position: 'sticky', top: 0 }}>
                <tr>
                  <th>Select</th>
                  <th>Installment No.</th>
                  <th>Period</th>
                  <th>Premium Amount</th>
                  <th>Due Date</th>
                  <th>Grace Period End</th>
                  <th>Penalty</th>
                  <th>Paid</th>
                  <th>Due Today</th>
                  <th>Payment Status</th>
                </tr>
              </thead>
              <tbody>
                {policy.installments.map((inst) => (
                  <tr key={inst.installmentId}>
                    <td className="text-center">
                      {inst.payable && (
                        <input type="checkbox" className="form-check-input"
                               checked={selectedIds.includes(inst.installmentId)}
                               onChange={() => toggleInstallment(inst.installmentId)} />
                      )}
                    </td>
                    <td>{inst.installmentNumber}</td>
                    <td>{inst.premiumPeriod}</td>
                    <td>{formatCurrency(inst.premiumAmount)}</td>
                    <td>{formatDate(inst.dueDate)}</td>
                    <td>{formatDate(inst.gracePeriodEndDate)}</td>
                    <td>{Number(inst.penaltyAmount) > 0 ? formatCurrency(inst.penaltyAmount) : '-'}</td>
                    <td>{formatCurrency(inst.amountPaid)}</td>
                    <td>{inst.payable ? formatCurrency(inst.amountDueToday) : '-'}</td>
                    <td><span className={`badge bg-${statusColor(inst.paymentStatus)}`}>{formatEnum(inst.paymentStatus)}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* C. Payment form */}
          {policy.premiumPaymentStatus !== 'FULLY_PAID' && (
            <div className="card mt-3">
              <div className="card-body row g-3 align-items-end">
                <div className="col-md-3">
                  <div className="text-muted small">Selected: {selectedIds.length} installment(s)</div>
                  <div className="fs-5 fw-semibold">{formatCurrency(selectedTotal)}</div>
                </div>
                <div className="col-md-3">
                  <label className="form-label">Amount (optional, partial payment)</label>
                  <input type="number" min="1" step="0.01" className="form-control" value={amount}
                         disabled={selectedIds.length !== 1} placeholder="Full amount"
                         onChange={(e) => { setAmount(e.target.value); setPaymentRequestId(null); }} />
                </div>
                <div className="col-md-3">
                  <label className="form-label">Payment Method</label>
                  <select className="form-select" value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)}>
                    {PAYMENT_METHODS.map((method) => <option key={method} value={method}>{formatEnum(method)}</option>)}
                  </select>
                </div>
                <div className="col-md-3">
                  <button className="btn btn-success w-100" onClick={handlePay} disabled={paying || selectedIds.length === 0}>
                    {paying ? 'Processing...' : 'Pay Now'}
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* D. Payment history */}
          <PaymentHistory history={history} />
        </>
      )}
    </>
  );
}

function PaymentHistory({ history }) {
  return (
    <>
      <h5 className="mt-4">Payment History</h5>
      {history.length === 0 ? (
        <div className="alert alert-light border">No payments have been made for this policy yet.</div>
      ) : (
        <div className="table-responsive">
          <table className="table table-sm table-bordered bg-white align-middle">
            <thead className="table-light">
              <tr>
                <th>Payment Date</th><th>Installment</th><th>Transaction Ref</th><th>Receipt No.</th>
                <th>Premium Paid</th><th>Penalty Paid</th><th>Total Paid</th><th>Method</th>
              </tr>
            </thead>
            <tbody>
              {history.map((p) => (
                <tr key={p.transactionReference}>
                  <td>{formatDate(p.paymentDate)}</td>
                  <td>#{p.installmentNumber}</td>
                  <td className="small">{p.transactionReference}</td>
                  <td>{p.receiptNumber}</td>
                  <td>{formatCurrency(p.premiumPaid)}</td>
                  <td>{formatCurrency(p.penaltyPaid)}</td>
                  <td className="fw-semibold">{formatCurrency(p.totalPaid)}</td>
                  <td>{formatEnum(p.paymentMethod)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}

function Summary({ label, value }) {
  return (
    <div className="col-md-3 col-6 mb-2">
      <div className="text-muted small">{label}</div>
      <div className="fw-semibold">{value}</div>
    </div>
  );
}

function ReceiptTable({ receipts }) {
  return (
    <div className="card border-success mb-3">
      <div className="card-header bg-success text-white">Payment Receipt</div>
      <div className="card-body p-0">
        <table className="table table-sm mb-0">
          <thead>
            <tr>
              <th>Installment</th><th>Transaction Ref</th><th>Receipt No.</th><th>Date</th>
              <th>Premium Paid</th><th>Penalty Paid</th><th>New Status</th>
            </tr>
          </thead>
          <tbody>
            {receipts.map((r) => (
              <tr key={r.transactionReference}>
                <td>#{r.installmentNumber}</td>
                <td>{r.transactionReference}</td>
                <td>{r.receiptNumber}</td>
                <td>{formatDate(r.paymentDate)}</td>
                <td>{formatCurrency(r.premiumPaid)}</td>
                <td>{formatCurrency(r.penaltyPaid)}</td>
                <td>{formatEnum(r.newStatus)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
