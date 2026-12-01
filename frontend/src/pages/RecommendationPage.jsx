import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { getErrorMessage, getFieldErrors } from '../api/axiosClient';
import Loading from '../components/Loading';
import Message from '../components/Message';
import { formatCurrency, formatEnum, statusColor, todayIso } from '../utils/format';

const POLICY_TYPES = ['LIFE', 'HEALTH', 'MOTOR'];

// FR-2: AI insurance recommendations
export default function RecommendationPage() {
  const navigate = useNavigate();

  // Form fields - all optional, but at least one is needed
  const [form, setForm] = useState({ dateOfBirth: '', insuranceGoals: '', preferredTermYears: '', policyType: '' });

  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});

  // One handler for every input: uses the input's "name" to update the right field
  function handleChange(event) {
    setForm({ ...form, [event.target.name]: event.target.value });
  }

  async function handleSubmit(event) {
    event.preventDefault();

    if (!form.dateOfBirth && !form.insuranceGoals.trim() && !form.preferredTermYears && !form.policyType) {
      setError('Please fill at least one field.');
      return;
    }

    // Empty fields are sent as null
    const request = {
      dateOfBirth: form.dateOfBirth || null,
      insuranceGoals: form.insuranceGoals.trim() || null,
      preferredTermYears: form.preferredTermYears ? Number(form.preferredTermYears) : null,
      policyType: form.policyType || null,
    };

    setLoading(true);
    setError('');
    setFieldErrors({});
    setResult(null);
    try {
      const response = await api.post('/recommendations', request);
      setResult(response.data);
    } catch (err) {
      setError(getErrorMessage(err));
      setFieldErrors(getFieldErrors(err));
    } finally {
      setLoading(false);
    }
  }

  return (
    <>
      <h3 className="mb-3">AI Policy Recommendations</h3>

      <div className="card mb-4">
        <div className="card-body">
          <p className="text-muted">
            Tell us about yourself. Leave Date of Birth empty to use the one in your profile.
          </p>
          <form onSubmit={handleSubmit} noValidate>
            <div className="row g-3">
              <div className="col-md-3">
                <label className="form-label">Date of Birth</label>
                <input type="date" name="dateOfBirth" max={todayIso()} value={form.dateOfBirth} onChange={handleChange}
                       className={`form-control ${fieldErrors.dateOfBirth ? 'is-invalid' : ''}`} />
                <div className="invalid-feedback">{fieldErrors.dateOfBirth}</div>
              </div>
              <div className="col-md-3">
                <label className="form-label">Preferred Term (years)</label>
                <input type="number" min="1" name="preferredTermYears" value={form.preferredTermYears} onChange={handleChange}
                       className={`form-control ${fieldErrors.preferredTermYears ? 'is-invalid' : ''}`} />
                <div className="invalid-feedback">{fieldErrors.preferredTermYears}</div>
              </div>
              <div className="col-md-3">
                <label className="form-label">Insurance Type</label>
                <select name="policyType" className="form-select" value={form.policyType} onChange={handleChange}>
                  <option value="">Any</option>
                  {POLICY_TYPES.map((type) => <option key={type} value={type}>{type}</option>)}
                </select>
              </div>
              <div className="col-12">
                <label className="form-label">Insurance Goals and Preferences</label>
                <textarea name="insuranceGoals" rows="2" maxLength="500" value={form.insuranceGoals} onChange={handleChange}
                          className="form-control" placeholder="e.g. Health cover for my family, low monthly premium" />
              </div>
            </div>
            <button type="submit" className="btn btn-primary mt-3" disabled={loading}>
              {loading ? 'Generating...' : 'Get Recommendations'}
            </button>
          </form>
        </div>
      </div>

      <Message type="danger" text={error} />
      {loading && <Loading text="Asking the AI for the best products for you..." />}

      {result && (
        <>
          <Message type={result.recommendations.length ? 'success' : 'warning'}
                   text={`${result.message} (Your age: ${result.customerAge})`} />

          {result.recommendations.length > 0 && (
            <div className="table-responsive">
              <table className="table table-bordered bg-white align-middle">
                <thead className="table-primary">
                  <tr>
                    <th>Rank</th>
                    <th>Product Code</th>
                    <th>Policy Name</th>
                    <th>Policy Type</th>
                    <th>Policy Term</th>
                    <th>Sum Insured</th>
                    <th>Premium Frequency</th>
                    <th>Premium Amount</th>
                    <th>Recommendation Reason</th>
                    <th>Suitability</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {result.recommendations.map((rec) => (
                    <tr key={rec.productId}>
                      <td>{rec.rank}</td>
                      <td className="fw-semibold">{rec.productCode}</td>
                      <td>{rec.policyName}</td>
                      <td>{rec.policyType}</td>
                      <td>{rec.policyTermYears} years</td>
                      <td>{formatCurrency(rec.sumInsured)}</td>
                      <td>{formatEnum(rec.premiumFrequency)}</td>
                      <td>{formatCurrency(rec.premiumAmount)}</td>
                      <td style={{ minWidth: 250 }}>{rec.recommendationReason}</td>
                      <td><span className={`badge bg-${statusColor(rec.suitability)}`}>{rec.suitability}</span></td>
                      <td>
                        {/* recommendationId lets the backend record that this recommendation was selected */}
                        <button className="btn btn-sm btn-primary"
                                onClick={() => navigate(`/register/${rec.productId}?recommendationId=${rec.recommendationId}`)}>
                          Register
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <small className="text-muted">
            Generated by: {result.aiModel} (prompt {result.promptVersion}) | Request ID: {result.requestId}
          </small>
        </>
      )}
    </>
  );
}
