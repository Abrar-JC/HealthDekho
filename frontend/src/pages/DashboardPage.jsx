import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { getErrorMessage } from '../api/axiosClient';
import { useAuth } from '../context/AuthContext';
import Loading from '../components/Loading';
import Message from '../components/Message';
import { formatCurrency, formatDate, formatEnum, statusColor } from '../utils/format';

// FR-1 B: Customer dashboard - all policies of the logged-in customer
export default function DashboardPage() {
  const { user } = useAuth();
  const [policies, setPolicies] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // useEffect with [] runs once when the page opens
  useEffect(() => {
    api.get('/policies/my')
      .then((response) => setPolicies(response.data))
      .catch((err) => setError(getErrorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  return (
    <>
      <div className="d-flex justify-content-between align-items-center mb-3">
        <h3>Welcome, {user.name}</h3>
        <div>
          <Link to="/products" className="btn btn-outline-primary me-2">View Available Policies</Link>
          <Link to="/recommendations" className="btn btn-primary">Get AI Recommendations</Link>
        </div>
      </div>

      <h5 className="mb-3">My Insurance Policies</h5>
      <Message type="danger" text={error} />

      {loading ? (
        <Loading text="Loading your policies..." />
      ) : policies.length === 0 && !error ? (
        <div className="alert alert-info">
          You have not registered any insurance policy yet. <Link to="/products">Browse available policies</Link>.
        </div>
      ) : (
        <div className="table-responsive">
          <table className="table table-bordered table-hover bg-white align-middle">
            <thead className="table-primary">
              <tr>
                <th>Policy Identifier</th>
                <th>Policy Name</th>
                <th>Policy Type</th>
                <th>Policy Term</th>
                <th>Start Date</th>
                <th>Maturity Date</th>
                <th>Premium Frequency</th>
                <th>Premium Amount</th>
                <th>Sum Insured</th>
                <th>Status</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {policies.map((policy) => (
                <tr key={policy.policyNumber}>
                  <td className="fw-semibold">{policy.policyNumber}</td>
                  <td>{policy.policyName}</td>
                  <td>{policy.policyType}</td>
                  <td>{policy.policyTermYears} years</td>
                  <td>{formatDate(policy.policyStartDate)}</td>
                  <td>{formatDate(policy.policyMaturityDate)}</td>
                  <td>{formatEnum(policy.premiumFrequency)}</td>
                  <td>{formatCurrency(policy.premiumAmount)}</td>
                  <td>{formatCurrency(policy.sumInsured)}</td>
                  <td><span className={`badge bg-${statusColor(policy.policyStatus)}`}>{policy.policyStatus}</span></td>
                  <td>
                    <Link to={`/payments?policy=${policy.policyNumber}`} className="btn btn-sm btn-outline-success">
                      Pay Premium
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
