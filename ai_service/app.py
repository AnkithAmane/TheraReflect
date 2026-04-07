from flask import Flask, request, jsonify
from flask_cors import CORS
from transformers import AutoTokenizer, AutoModelForSequenceClassification, AutoModelForSeq2SeqLM
import torch
import torch.nn.functional as F

app = Flask(__name__)
CORS(app)

print("🚀 TheraReflect AI Engine – loading models…")

# ── Diagnosis model (28 emotions via RoBERTa) ──────────────────────────────
m_name      = "SamLowe/roberta-base-go_emotions"
m_tokenizer = AutoTokenizer.from_pretrained(m_name)
m_model     = AutoModelForSequenceClassification.from_pretrained(m_name)

# ── Summarisation model (BART) ─────────────────────────────────────────────
b_name      = "facebook/bart-large-cnn"
b_tokenizer = AutoTokenizer.from_pretrained(b_name)
b_model     = AutoModelForSeq2SeqLM.from_pretrained(b_name)

# ── Clinical label mapping ─────────────────────────────────────────────────
CLINICAL_MAP = {
    'remorse': 'Depression', 'grief': 'Depression',
    'sadness': 'Depression', 'disappointment': 'Depression',
    'nervousness': 'Anxiety', 'fear': 'Anxiety',
    'anxiety': 'Anxiety',   'embarrassment': 'Anxiety',
    'desire': 'Addiction',
    'anger': 'Stress', 'annoyance': 'Stress',
    'disapproval': 'Stress', 'disgust': 'Stress',
    'joy': 'Positive', 'love': 'Positive', 'excitement': 'Positive',
    'optimism': 'Positive', 'pride': 'Positive',
    'relief': 'Positive', 'gratitude': 'Positive',
    'confusion': 'Cognitive Distress', 'surprise': 'Cognitive Distress',
}

# ── Patient-facing suggestions per clinical category ──────────────────────
SUGGESTIONS = {
    'Depression': [
        "Try a 10-minute walk outside — sunlight and movement help lift mood.",
        "Reach out to a trusted friend or family member today.",
        "Write 3 things you are grateful for, however small they feel.",
        "Maintain a consistent sleep routine — sleep and mood are deeply linked."
    ],
    'Anxiety': [
        "Practice box breathing: inhale 4s → hold 4s → exhale 4s → hold 4s.",
        "Break your to-do list into 3 small, achievable tasks for today.",
        "Listen to calming music or a 5-minute guided meditation.",
        "Try a 30-minute phone-free break to reduce information overload."
    ],
    'Stress': [
        "Do a 5-minute progressive muscle relaxation — tense then release each muscle group.",
        "Write down your stressors and circle the one you can act on today.",
        "A warm shower or bath can meaningfully reduce cortisol levels.",
        "Identify one commitment you can pause or delegate this week."
    ],
    'Positive': [
        "Note what made today good — anchor this feeling.",
        "Share your positive mood with someone who might need it.",
        "This is a great time to work on a goal you have been putting off.",
        "Take a moment to appreciate your own resilience and progress."
    ],
    'Cognitive Distress': [
        "Write the thought that is confusing you — externalising it often helps.",
        "Ask: 'Is this a fact, or is it an interpretation?' — challenge the assumption.",
        "Break the problem into the smallest possible first step.",
        "Talk it through with your therapist — clarity often comes through dialogue."
    ],
    'Addiction': [
        "Acknowledge the urge without acting on it — it will pass in minutes.",
        "Distract with a physical activity: a walk, stretching, or cold water on your face.",
        "Reach out to your therapist or a support line right now.",
        "Write about the trigger — understanding it is the first step to breaking the cycle."
    ],
    'General Observation': [
        "Stay hydrated and have a balanced meal — physical basics affect mood.",
        "Keep journaling daily — patterns become visible over time.",
        "Aim for 7–8 hours of sleep tonight.",
        "If something feels off, consider sharing it with your therapist."
    ]
}

def map_clinical_label(label: str) -> str:
    return CLINICAL_MAP.get(label.lower(), 'General Observation')


@app.route('/analyze', methods=['POST'])
def analyze():
    try:
        data = request.json
        text = data.get('text', '').strip()
        if not text:
            return jsonify({"error": "No text provided"}), 400

        # ── Part 1: Emotion classification ────────────────────────────────
        inputs = m_tokenizer(text, return_tensors="pt", truncation=True, max_length=512)
        with torch.no_grad():
            outputs = m_model(**inputs)
        probs = F.softmax(outputs.logits, dim=-1)

        top3_probs, top3_idx = torch.topk(probs, 3)

        # Primary diagnosis (guaranteed non-null)
        primary_raw      = m_model.config.id2label[top3_idx[0][0].item()].capitalize()
        primary_diagnosis = map_clinical_label(primary_raw)

        # Build breakdown string
        parts = []
        for i in range(3):
            pct = int(top3_probs[0][i].item() * 100)
            if pct < 1:
                continue
            raw      = m_model.config.id2label[top3_idx[0][i].item()].capitalize()
            clinical = map_clinical_label(raw)
            if clinical == 'Positive':
                parts.append(f"{raw} ({pct}%)")
            else:
                parts.append(f"{raw} ({clinical}) {pct}%")

        breakdown = ", ".join(parts)

        # ── Part 2: Summarisation ─────────────────────────────────────────
        b_inputs = b_tokenizer([text], max_length=1024, return_tensors="pt", truncation=True)
        summary_ids = b_model.generate(
            b_inputs["input_ids"],
            num_beams=4,
            max_length=60,
            min_length=5,
            length_penalty=1.0,
            early_stopping=True
        )
        summary = b_tokenizer.decode(summary_ids[0], skip_special_tokens=True)

        # ── Part 3: Personalised suggestions ─────────────────────────────
        suggestions = SUGGESTIONS.get(primary_diagnosis, SUGGESTIONS['General Observation'])

        return jsonify({
            "diagnosis":   primary_diagnosis,
            "breakdown":   breakdown,
            "summary":     summary,
            "suggestions": suggestions   # ← NEW: list of 4 suggestion strings
        })

    except Exception as e:
        print(f"ERROR in /analyze: {e}")
        return jsonify({"error": str(e)}), 500


@app.route('/health', methods=['GET'])
def health():
    return jsonify({"status": "ok", "models_loaded": True})


if __name__ == '__main__':
    print("\n✅ TheraReflect AI Service ready on port 5000")
    app.run(port=5000, debug=False)
