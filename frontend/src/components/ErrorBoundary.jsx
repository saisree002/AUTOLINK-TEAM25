import { Component } from "react";

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch(error, info) {
    console.error("AutoLink UI crashed:", error, info);
  }

  handleReload = () => {
    window.location.href = "/login";
  };

  render() {
    if (this.state.hasError) {
      return (
        <div className="app-shell">
          <div className="livery-stripe" />
          <div className="content" style={{ textAlign: "center", marginTop: 60 }}>
            <h2 style={{ marginBottom: 10 }}>Something went wrong</h2>
            <p style={{ color: "var(--muted)", marginBottom: 20 }}>
              An unexpected error occurred. Please try again.
            </p>
            <button className="btn btn-primary" onClick={this.handleReload}>
              Back to Login
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
