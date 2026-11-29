import { useState } from 'react';
import { Link } from 'react-router-dom';
import api, { getErrorMessage } from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';
import Loading from '../components/Loading';
import Message from '../components/Message';
import { formatCurrency, formatDate, formatEnum, statusColor } from '../utils/format';

const PAGE_SIZE = 10;

// FR-5: Search policies by policy identifier, customer name, or policy identifier + date of birth
export default function SearchPage() {
  const { isAdmin } = useAuth();

  const [form, setForm] = useState({ customerName: '', policyNumber: '', dateOfBirth: '' });
  const [result, setResult] = useState(null);   // { content, page, totalPages, totalElements }
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  function handleChange(event) {
    setForm({ ...form, [event.target.name]: event.target.value });
  }

  // Same rules as the backend: number, name, or number + DOB
  function validate() {
    const hasNumber = form.policyNumber.trim() !== '';
    const hasName = form.customerName.trim() !== '';
    if (!hasNumber && !hasName) return 'Enter a policy identifier or a customer name.';
    if (hasNumber && hasName) return 'Search by policy identifier OR customer name, not both.';
    if (form.dateOfBirth && !hasNumber) return 'Date of birth can only be used with the policy identifier.';
    if (hasName && form.customerName.trim().length < 2) return 'Customer name must have at least 2 characters.';
    return '';
  }

  async function search(page) {
    const validationError = validate();
    if (validationError) {
      setError(validationError);
      return;
    }

    setLoading(true);
    setError('');
    try {
      const response = await api.get('/policies/search', {
        params: {
          policyNumber: form.policyNumber.trim() || undefined,   // undefined = not sent
          customerName: form.customerName.trim() || undefined,
          dateOfBirth: form.dateOfBirth || undefined,
          page,
          size: PAGE_SIZE,
        },
      });
      setResult(response.data);
    } catch (err) {
      setError(getErrorMessage(err));
      setResult(null);
    } finally {
      setLoading(false);
    }
  }

  function handleSubmit(event) {
    event.preventDefault();
    search(0);
  }

  function handleClear() {
    setForm({ customerName: '', policyNumber: '', dateOfBirth: '' });
    setResult(null);
    setError('');
  }

  return (
    <>
      <h3 className="mb-1">Search Policies</h3>
      <p className="text-muted">
        {isAdmin ? 'Search across all customers.' : 'Search within your own policies.'}
        {' '}Use: policy identifier, customer name, or policy identifier + date of birth.
      </p>

      <form className="card card-body mb-3" onSubmit={handleSubmit} noValidate>
        <div className="row g-3">
          <div className="col-md-4">
            <label className="form-label">Customer Name</label>
            <input name="customerName" className="form-control" value={form.customerName} onChange={handleChange} />
          </div>
          <div className="col-md-4">
            <label className="form-label">Policy Identifier</label>
            <input name="policyNumber" className="form-control" placeholder="HDK-2026-1001"
                   value={form.policyNumber} onChange={handleChange} />
          </div>
          <div className="col-md-4">
            <label className="form-label">Date of Birth</label>
            <input type="date" name="dateOfBirth" className="form-control" value={form.dateOfBirth} onChange={handleChange} />
          </div>
        </div>
        <div className="mt-3">
          <button type="submit" className="btn btn-primary me-2" disabled={loading}>Search</button>
          <button type="button" className="btn btn-outline-secondary" onClick={handleClear}>Clear</button>
        </div>
      </form>

      <Message type="danger" text={error} onClose={() => setError('')} />
      {loading && <Loading text="Searching..." />}

      {result && !loading && (
        result.content.length === 0 ? (
          <div className="alert alert-info">No matching policies found.</div>
        ) : (
          <>
            <div className="text-muted mb-2">{result.totalElements} result(s) found</div>
            <div className="table-responsive">
              <table className="table table-bordered table-hover bg-white align-middle">
                <thead className="table-primary">
                  <tr>
                    <th>Policy Identifier</th>
                    <th>Customer Name</th>
                    <th>Date of Birth</th>
                    <th>Policy Name</th>
                    <th>Policy Type</th>
                    <th>Start Date</th>
                    <th>Maturity Date</th>
                    <th>Total Premium Payable</th>
                    <th>Payment Status</th>
                    <th>Total Premium Paid</th>
                    <th>Remaining Premium</th>
                  </tr>
                </thead>
                <tbody>
                  {result.content.map((row) => (
                    <tr key={row.policyNumber}>
                      <td><Link to={`/payments?policy=${row.policyNumber}`}>{row.policyNumber}</Link></td>
                      <td>{row.customerName}</td>
                      <td>{formatDate(row.dateOfBirth)}</td>
                      <td>{row.policyName}</td>
                      <td>{row.policyType}</td>
                      <td>{formatDate(row.policyStartDate)}</td>
                      <td>{formatDate(row.policyMaturityDate)}</td>
                      <td>{formatCurrency(row.totalPremiumPayable)}</td>
                      <td><span className={`badge bg-${statusColor(row.premiumPaymentStatus)}`}>{formatEnum(row.premiumPaymentStatus)}</span></td>
                      <td>{formatCurrency(row.totalPremiumPaid)}</td>
                      <td>{formatCurrency(row.remainingPremium)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            {result.totalPages > 1 && (
              <div className="d-flex align-items-center gap-2">
                <button className="btn btn-sm btn-outline-primary" disabled={result.page === 0}
                        onClick={() => search(result.page - 1)}>Previous</button>
                <span>Page {result.page + 1} of {result.totalPages}</span>
                <button className="btn btn-sm btn-outline-primary" disabled={result.page + 1 >= result.totalPages}
                        onClick={() => search(result.page + 1)}>Next</button>
              </div>
            )}
          </>
        )
      )}
    </>
  );
}
