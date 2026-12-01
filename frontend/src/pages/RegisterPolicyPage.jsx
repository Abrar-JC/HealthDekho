import { useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import api, { getErrorMessage } from '../api/axiosClient';
import Loading from '../components/Loading';
import Message from '../components/Message';
import { formatCurrency, formatDate, formatEnum, todayIso } from '../utils/format';

// FR-3: Policy registration form.
// Customer details and product details are filled in automatically.
// Only the start date can be changed; the backend recalculates maturity date and total premium.
export default function RegisterPolicyPage() {
  const { productId } = useParams(); // from the URL /register/:productId
  const [searchParams] = useSearchParams();
  const recommendationId = searchParams.get('recommendationId'); // set when coming from AI recommendations
  const [alreadyRegistered, setAlreadyRegistered] = useState(false);

  const [customer, setCustomer] = useState(null);
  const [preview, setPreview] = useState(null);
  const [startDate, setStartDate] = useState(todayIso());

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(null);

  // 1. Load the logged-in customer's details once
  useEffect(() => {
    api.get('/customers/me')
      .then((response) => setCustomer(response.data))
      .catch((err) => setError(getErrorMessage(err)));
  }, []);

  // 2. Load the calculated values every time the start date changes
  useEffect(() => {
    if (!startDate) return;
    api.get('/policies/preview', { params: { productId, startDate } })
      .then((response) => setPreview(response.data))
      .catch((err) => setError(getErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [productId, startDate]);

  async function handleSubmit(event) {
    event.preventDefault();

    // Validate before submitting
    if (!startDate) {
      setError('Policy start date is required.');
      return;
    }
    if (startDate < todayIso()) {
      setError('Policy start date cannot be in the past.');
      return;
    }

    setSubmitting(true);
    setError('');
    try {
      const response = await api.post('/policies', {
        productId: Number(productId),
        policyStartDate: startDate,
        recommendationId: recommendationId ? Number(recommendationId) : null,
      });
      setSuccess(response.data);
    } catch (err) {
      setError(getErrorMessage(err)); // e.g. age not eligible, already registered
      setAlreadyRegistered(err.response?.status === 409); // 409 Conflict = customer already has this policy
    } finally {
      setSubmitting(false);
    }
  }

  if (loading && !error) return <Loading text="Preparing registration form..." />;

  // After a successful registration, show the confirmation
  if (success) {
    return (
      <div className="card border-success">
        <div className="card-body text-center p-5">
          <h3 className="text-success">Registration Successful</h3>
          <p className="lead">{success.message}</p>
          <h4 className="my-3">Policy Identifier: <span className="badge bg-success">{success.policyNumber}</span></h4>
          <p>
            Maturity date: {formatDate(success.policyMaturityDate)} | Installments: {success.numberOfInstallments} |
            Total premium: {formatCurrency(success.totalPremiumPayable)}
          </p>
          <Link to="/dashboard" className="btn btn-primary me-2">Go to My Policies</Link>
          <Link to={`/payments?policy=${success.policyNumber}`} className="btn btn-outline-success">Pay First Premium</Link>
        </div>
      </div>
    );
  }

  return (
    <>
      <h3 className="mb-3">Policy Registration</h3>
      <Message type="danger" text={error} onClose={() => setError('')} />
      {alreadyRegistered && (
        <p>
          You can find it on your dashboard: <Link to="/dashboard">Go to My Policies</Link>
        </p>
      )}

      {customer && preview && (
        <form onSubmit={handleSubmit}>
          <div className="row g-4">
            {/* Customer details (read-only) */}
            <div className="col-md-5">
              <div className="card h-100">
                <div className="card-header fw-semibold">Customer Details</div>
                <div className="card-body">
                  <ReadOnlyField label="Customer Name" value={customer.customerName} />
                  <ReadOnlyField label="Date of Birth" value={`${formatDate(customer.dateOfBirth)} (Age ${customer.age})`} />
                  <ReadOnlyField label="Email" value={customer.email} />
                  <ReadOnlyField label="Phone" value={customer.phoneNumber} />
                </div>
              </div>
            </div>

            {/* Policy details (read-only, except start date) */}
            <div className="col-md-7">
              <div className="card h-100">
                <div className="card-header fw-semibold">Policy Details</div>
                <div className="card-body">
                  <div className="row">
                    <div className="col-md-6"><ReadOnlyField label="Policy Name" value={`${preview.policyName} (${preview.productCode})`} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Policy Type" value={preview.policyType} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Policy Term" value={`${preview.policyTermYears} years`} /></div>
                    <div className="col-md-6">
                      <label className="form-label">Policy Start Date</label>
                      <input type="date" className="form-control mb-3" min={todayIso()} value={startDate} required
                             onChange={(e) => setStartDate(e.target.value)} />
                    </div>
                    <div className="col-md-6"><ReadOnlyField label="Policy Maturity Date" value={formatDate(preview.policyMaturityDate)} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Premium Payment Frequency" value={formatEnum(preview.premiumFrequency)} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Premium Amount" value={formatCurrency(preview.premiumAmount)} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Sum Insured" value={formatCurrency(preview.sumInsured)} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Number of Installments" value={preview.numberOfInstallments} /></div>
                    <div className="col-md-6"><ReadOnlyField label="Total Premium Payable" value={formatCurrency(preview.totalPremiumPayable)} /></div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div className="mt-4">
            <button type="submit" className="btn btn-success me-2" disabled={submitting}>
              {submitting ? 'Registering...' : 'Confirm Registration'}
            </button>
            <Link to="/products" className="btn btn-outline-secondary">Cancel</Link>
          </div>
        </form>
      )}
    </>
  );
}

// Small helper component: a label + a read-only (disabled) input
function ReadOnlyField({ label, value }) {
  return (
    <div className="mb-3">
      <label className="form-label">{label}</label>
      <input className="form-control" value={value ?? ''} readOnly disabled />
    </div>
  );
}
