import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { getErrorMessage } from '../api/axiosClient';
import Loading from '../components/Loading';
import Message from '../components/Message';
import { formatCurrency, formatEnum } from '../utils/format';

// FR-1 C: Available insurance products (products the customer does not own yet)
export default function AvailablePoliciesPage() {
  const navigate = useNavigate();
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Filters (done in the browser - the list is small)
  const [searchText, setSearchText] = useState('');
  const [typeFilter, setTypeFilter] = useState('');

  useEffect(() => {
    api.get('/products/available')
      .then((response) => setProducts(response.data))
      .catch((err) => setError(getErrorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  // Unique policy types for the dropdown, e.g. ["HEALTH", "LIFE", "MOTOR"]
  const policyTypes = [...new Set(products.map((p) => p.policyType))];

  const filteredProducts = products.filter((product) => {
    const text = searchText.toLowerCase();
    const matchesText = product.policyName.toLowerCase().includes(text)
      || product.productCode.toLowerCase().includes(text);
    const matchesType = !typeFilter || product.policyType === typeFilter;
    return matchesText && matchesType;
  });

  return (
    <>
      <h3 className="mb-3">Available Insurance Policies</h3>
      <Message type="danger" text={error} />

      <div className="row g-2 mb-3">
        <div className="col-md-6">
          <input className="form-control" placeholder="Search by product code or name"
                 value={searchText} onChange={(e) => setSearchText(e.target.value)} />
        </div>
        <div className="col-md-3">
          <select className="form-select" value={typeFilter} onChange={(e) => setTypeFilter(e.target.value)}>
            <option value="">All policy types</option>
            {policyTypes.map((type) => <option key={type} value={type}>{type}</option>)}
          </select>
        </div>
      </div>

      {loading ? (
        <Loading text="Loading products..." />
      ) : filteredProducts.length === 0 && !error ? (
        <div className="alert alert-info">No insurance products available for you.</div>
      ) : (
        <div className="table-responsive">
          <table className="table table-bordered table-hover bg-white align-middle">
            <thead className="table-primary">
              <tr>
                <th>Product Code</th>
                <th>Policy Name</th>
                <th>Policy Type</th>
                <th>Policy Term</th>
                <th>Sum Insured</th>
                <th>Premium Frequency</th>
                <th>Premium Amount</th>
                <th>Entry Age</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {filteredProducts.map((product) => (
                <tr key={product.productId}>
                  <td className="fw-semibold">{product.productCode}</td>
                  <td>{product.policyName}</td>
                  <td>{product.policyType}</td>
                  <td>{product.policyTermYears} years</td>
                  <td>{formatCurrency(product.sumInsured)}</td>
                  <td>{formatEnum(product.premiumFrequency)}</td>
                  <td>{formatCurrency(product.premiumAmount)}</td>
                  <td>{product.minEntryAge} - {product.maxEntryAge}</td>
                  <td>
                    <button className="btn btn-sm btn-primary" onClick={() => navigate(`/register/${product.productId}`)}>
                      Register
                    </button>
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
