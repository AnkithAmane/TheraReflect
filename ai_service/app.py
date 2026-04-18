"""
TheraReflect AI Service
=======================
Endpoints:
  POST /analyze   – Emotion classification + summary + AI-generated suggestions
  GET  /health    – Liveness check
  GET  /metrics   – Live model performance metrics (pulls real data from Spring API)
"""

from flask import Flask, request, jsonify
from flask_cors import CORS
from transformers import (
    AutoTokenizer,
    AutoModelForSequenceClassification,
    AutoModelForSeq2SeqLM,
)
import torch
import torch.nn.functional as F
import time
import requests

app = Flask(__name__)
CORS(app)

SPRING_METRICS_URL = "http://127.0.0.1:8081/api/metrics"

print("🚀 TheraReflect AI Engine – loading models…")
_load_start = time.time()

CLS_NAME      = "SamLowe/roberta-base-go_emotions"
cls_tokenizer = AutoTokenizer.from_pretrained(CLS_NAME)
cls_model     = AutoModelForSequenceClassification.from_pretrained(CLS_NAME)
cls_model.eval()

GEN_NAME      = "facebook/bart-large-cnn"
gen_tokenizer = AutoTokenizer.from_pretrained(GEN_NAME)
gen_model     = AutoModelForSeq2SeqLM.from_pretrained(GEN_NAME)
gen_model.eval()

_load_time = round(time.time() - _load_start, 1)
print(f"✅ Models loaded in {_load_time}s")

CLINICAL_MAP = {
    "remorse": "Depression", "grief": "Depression",
    "sadness": "Depression", "disappointment": "Depression",
    "nervousness": "Anxiety", "fear": "Anxiety",
    "anxiety": "Anxiety", "embarrassment": "Anxiety",
    "desire": "Addiction",
    "anger": "Stress", "annoyance": "Stress",
    "disapproval": "Stress", "disgust": "Stress",
    "joy": "Positive", "love": "Positive", "excitement": "Positive",
    "optimism": "Positive", "pride": "Positive",
    "relief": "Positive", "gratitude": "Positive",
    "confusion": "Cognitive Distress", "surprise": "Cognitive Distress",
    "realization": "Cognitive Distress", "curiosity": "Cognitive Distress",
    "caring": "Positive", "amusement": "Positive",
    "approval": "Positive", "neutral": "General Observation",
}

SUGGESTION_PROMPTS = {
    "Depression": (
        "A person is feeling depressed and sad. They wrote: \"{text}\"\n"
        "Write 4 specific, compassionate, evidence-based mental health suggestions "
        "to help them feel better today. Each suggestion should be actionable and start with an emoji."
    ),
    "Anxiety": (
        "A person is feeling anxious and worried. They wrote: \"{text}\"\n"
        "Write 4 specific, calming, evidence-based suggestions to help reduce their anxiety. "
        "Each suggestion should be practical and start with an emoji."
    ),
    "Stress": (
        "A person is feeling stressed and overwhelmed. They wrote: \"{text}\"\n"
        "Write 4 specific, grounding, evidence-based suggestions to help them manage stress. "
        "Each suggestion should be actionable and start with an emoji."
    ),
    "Positive": (
        "A person is feeling positive and happy. They wrote: \"{text}\"\n"
        "Write 4 suggestions to help them maintain this positive energy. "
        "Each should be encouraging and start with an emoji."
    ),
    "Cognitive Distress": (
        "A person feels confused and mentally distressed. They wrote: \"{text}\"\n"
        "Write 4 specific, clarity-focused suggestions to help them organise their thoughts. "
        "Each suggestion should be structured and start with an emoji."
    ),
    "Addiction": (
        "A person is struggling with addictive urges. They wrote: \"{text}\"\n"
        "Write 4 compassionate, recovery-focused suggestions to help them. "
        "Each suggestion should be supportive and start with an emoji."
    ),
    "General Observation": (
        "A person wrote about their day in a mental health journal: \"{text}\"\n"
        "Write 4 general wellness suggestions to support their mental health. "
        "Each suggestion should be practical and start with an emoji."
    ),
}

def map_clinical_label(raw_label: str) -> str:
    return CLINICAL_MAP.get(raw_label.lower(), "General Observation")

def generate_text(prompt: str, max_new_tokens: int = 150) -> str:
    inputs = gen_tokenizer([prompt], max_length=512, truncation=True, return_tensors="pt")
    with torch.no_grad():
        ids = gen_model.generate(
            inputs["input_ids"],
            num_beams=4, max_new_tokens=max_new_tokens,
            min_length=20, length_penalty=1.2,
            early_stopping=True, no_repeat_ngram_size=3,
        )
    return gen_tokenizer.decode(ids[0], skip_special_tokens=True).strip()

def generate_suggestions(journal_text: str, clinical_category: str) -> list:
    prompt_template = SUGGESTION_PROMPTS.get(clinical_category, SUGGESTION_PROMPTS["General Observation"])
    truncated = journal_text[:300]
    prompt = prompt_template.format(text=truncated)
    raw = generate_text(prompt, max_new_tokens=200)
    suggestions = []
    for line in raw.split("\n"):
        line = line.strip()
        for prefix in ["1.", "2.", "3.", "4.", "-", "•", "*"]:
            if line.startswith(prefix):
                line = line[len(prefix):].strip()
                break
        if len(line) > 15:
            suggestions.append(line)
    suggestions = suggestions[:4]
    if not suggestions:
        suggestions = [
            "🌿 Take a short walk outside to clear your mind.",
            "💧 Stay hydrated and have a nourishing meal.",
            "📓 Keep journaling — patterns become visible over time.",
            "🤝 Share how you're feeling with your therapist.",
        ]
    return suggestions


@app.route("/analyze", methods=["POST"])
def analyze():
    t0 = time.time()
    try:
        data = request.json or {}
        text = data.get("text", "").strip()
        if not text:
            return jsonify({"error": "No text provided"}), 400

        enc = cls_tokenizer(text, return_tensors="pt", truncation=True, max_length=512)
        with torch.no_grad():
            logits = cls_model(**enc).logits
        probs = F.softmax(logits, dim=-1)
        top3_probs, top3_idx = torch.topk(probs, 3)

        primary_raw        = cls_model.config.id2label[top3_idx[0][0].item()].capitalize()
        primary_diagnosis  = map_clinical_label(primary_raw)
        primary_confidence = float(top3_probs[0][0].item())

        parts = []
        for i in range(3):
            pct = int(top3_probs[0][i].item() * 100)
            if pct < 1: continue
            raw      = cls_model.config.id2label[top3_idx[0][i].item()].capitalize()
            clinical = map_clinical_label(raw)
            if clinical == "Positive":
                parts.append(f"{raw} ({pct}%)")
            else:
                parts.append(f"{raw} → {clinical} ({pct}%)")
        breakdown = ", ".join(parts)

        sentiment_map = {
            "Positive": 0.85, "General Observation": 0.0,
            "Stress": -0.3, "Cognitive Distress": -0.4,
            "Anxiety": -0.65, "Addiction": -0.7, "Depression": -0.85,
        }
        sentiment_score = sentiment_map.get(primary_diagnosis, -0.1)

        b_enc = gen_tokenizer([text], max_length=1024, truncation=True, return_tensors="pt")
        with torch.no_grad():
            s_ids = gen_model.generate(
                b_enc["input_ids"], num_beams=4,
                max_new_tokens=60, min_length=5,
                length_penalty=1.0, early_stopping=True,
            )
        summary = gen_tokenizer.decode(s_ids[0], skip_special_tokens=True)

        suggestions = generate_suggestions(text, primary_diagnosis)
        elapsed_ms  = round((time.time() - t0) * 1000)

        return jsonify({
            "diagnosis":       primary_diagnosis,
            "breakdown":       breakdown,
            "summary":         summary,
            "suggestions":     suggestions,
            "sentiment_score": sentiment_score,
            "confidence":      round(primary_confidence * 100, 1),
            "inference_ms":    elapsed_ms,
        })

    except Exception as exc:
        print(f"[ERROR /analyze] {exc}")
        return jsonify({"error": str(exc)}), 500


@app.route("/metrics", methods=["GET"])
def metrics():
    """
    Fetches real computed metrics from the Spring Boot /api/metrics endpoint
    and adds AI model metadata alongside. Every number is derived from actual
    user data — nothing is hardcoded.
    """
    try:
        resp = requests.get(SPRING_METRICS_URL, timeout=10)
        db_metrics = resp.json()
    except Exception as e:
        db_metrics = {"error": f"Could not reach Spring metrics API: {str(e)}"}

    return jsonify({
        "source": "TheraReflect live database + AI model metadata",
        "ai_models": {
            "classifier":     CLS_NAME,
            "generator":      GEN_NAME,
            "load_time_s":    _load_time,
            "clinical_categories": list(set(CLINICAL_MAP.values())),
            "raw_labels_mapped": len(CLINICAL_MAP),
        },
        "live_db_metrics": db_metrics,
    })


@app.route("/health", methods=["GET"])
def health():
    return jsonify({"status": "ok", "models_loaded": True, "load_time_s": _load_time})


if __name__ == "__main__":
    print("\n✅ TheraReflect AI Service ready on port 5000")
    app.run(port=5000, debug=False)
