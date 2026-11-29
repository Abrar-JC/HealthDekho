import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

// Top menu. Customers and the admin see different links.
export default function NavBar() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate('/login');
  }

  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-primary mb-4">
      <div className="container">
        <Link className="navbar-brand fw-bold" to="/">HealthDekho</Link>

        <div className="navbar-nav me-auto">
          {!isAdmin && (
            <>
              <NavLink className="nav-link" to="/dashboard">My Policies</NavLink>
              <NavLink className="nav-link" to="/products">Available Policies</NavLink>
              <NavLink className="nav-link" to="/recommendations">AI Recommendations</NavLink>
            </>
          )}
          <NavLink className="nav-link" to="/payments">Premium Payment</NavLink>
          <NavLink className="nav-link" to="/search">Search Policies</NavLink>
        </div>

        <span className="navbar-text text-white me-3">
          {user.name} {isAdmin && <span className="badge bg-warning text-dark ms-1">ADMIN</span>}
        </span>
        <button className="btn btn-outline-light btn-sm" onClick={handleLogout}>Logout</button>
      </div>
    </nav>
  );
}
