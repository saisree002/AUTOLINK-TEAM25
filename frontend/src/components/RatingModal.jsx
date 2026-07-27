import { useState } from "react";

export default function RatingModal({ open, title, subtitle, onSubmit, onSkip, submitting }) {
  const [rating, setRating] = useState(0);
  const [hoverRating, setHoverRating] = useState(0);
  const [feedback, setFeedback] = useState("");

  if (!open) return null;

  const reset = () => {
    setRating(0);
    setHoverRating(0);
    setFeedback("");
  };

  const handleSubmit = () => {
    if (rating < 1) return;
    onSubmit(rating, feedback.trim());
    reset();
  };

  const handleSkip = () => {
    reset();
    onSkip();
  };

  return (
    <div className="modal-overlay" role="dialog" aria-modal="true" aria-labelledby="rating-modal-title">
      <div className="modal-card">
        <h3 id="rating-modal-title" style={{ marginBottom: 4 }}>{title}</h3>
        {subtitle && <p style={{ color: "var(--muted)", fontSize: 14 }}>{subtitle}</p>}

        <div className="star-rating" role="radiogroup" aria-label="Rating out of 5">
          {[1, 2, 3, 4, 5].map((n) => (
            <button
              type="button"
              key={n}
              className={n <= (hoverRating || rating) ? "filled" : ""}
              onMouseEnter={() => setHoverRating(n)}
              onMouseLeave={() => setHoverRating(0)}
              onClick={() => setRating(n)}
              aria-label={`${n} star${n > 1 ? "s" : ""}`}
              aria-pressed={rating === n}
            >
              ★
            </button>
          ))}
        </div>

        <div className="field">
          <label htmlFor="rating-feedback">Feedback (optional)</label>
          <textarea
            id="rating-feedback"
            value={feedback}
            onChange={(e) => setFeedback(e.target.value)}
            placeholder="How was it?"
            maxLength={500}
            rows={3}
            style={{
              width: "100%",
              padding: "10px 12px",
              borderRadius: 10,
              border: "1px solid var(--border)",
              fontFamily: "inherit",
              fontSize: 14,
              resize: "vertical",
            }}
          />
        </div>

        <div style={{ display: "flex", gap: 10, marginTop: 12 }}>
          <button type="button" className="btn btn-outline" onClick={handleSkip} disabled={submitting}>
            Skip
          </button>
          <button type="button" className="btn btn-primary" onClick={handleSubmit} disabled={rating < 1 || submitting}>
            {submitting ? "Submitting..." : "Submit Rating"}
          </button>
        </div>
      </div>
    </div>
  );
}
