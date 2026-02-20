from flask import Flask, request, jsonify
from flask_cors import CORS
from transformers import AutoTokenizer, AutoModelForSequenceClassification, AutoModelForSeq2SeqLM
import torch
import torch.nn.functional as F

app = Flask(__name__)
CORS(app)

print("🚀 AI ENGINE: SUB-CATEGORY DISPLAY MODE...")

# 1. DIAGNOSIS MODEL (28 Emotions)
m_name = "SamLowe/roberta-base-go_emotions" 
m_tokenizer = AutoTokenizer.from_pretrained(m_name)
m_model = AutoModelForSequenceClassification.from_pretrained(m_name)

# 2. SUMMARY MODEL
b_name = "facebook/bart-large-cnn"
b_tokenizer = AutoTokenizer.from_pretrained(b_name)
b_model = AutoModelForSeq2SeqLM.from_pretrained(b_name)

def map_clinical_label(label):
    label = label.lower()
    if label in ['remorse', 'grief', 'sadness', 'disappointment']: return "Depression"
    elif label in ['nervousness', 'fear', 'anxiety', 'embarrassment']: return "Anxiety"
    elif label == 'desire': return "Addiction" 
    elif label in ['anger', 'annoyance', 'disapproval', 'disgust']: return "Stress"
    elif label in ['joy', 'love', 'excitement', 'optimism', 'pride', 'relief', 'gratitude']: return "Positive"
    elif label in ['confusion', 'surprise']: return "Cognitive Distress"
    else: return "General Observation"

@app.route('/analyze', methods=['POST'])
def analyze():
    try:
        data = request.json
        text = data.get('text', '')
        if not text: return jsonify({"error": "No text provided"}), 400

        # --- PART 1: DIAGNOSIS (SUB-CATEGORY DISPLAY) ---
        inputs = m_tokenizer(text, return_tensors="pt", truncation=True, max_length=512)
        with torch.no_grad():
            outputs = m_model(**inputs)
        
        probs = F.softmax(outputs.logits, dim=-1)
        
        # Get Top 3 Raw Emotions
        top_3_probs, top_3_indices = torch.topk(probs, 3)
        
        breakdown_parts = []
        
        # FIX: GUARANTEE PRIMARY DIAGNOSIS IS NEVER NULL
        top_idx_0 = top_3_indices[0][0].item()
        top_raw_label_0 = m_model.config.id2label[top_idx_0].capitalize()
        primary_diagnosis = map_clinical_label(top_raw_label_0) 
        
        for i in range(3):
            prob_percent = int(top_3_probs[0][i].item() * 100)
            
            # Show everything above 1% to ensure breakdown isn't empty
            if prob_percent < 1: continue
            
            idx = top_3_indices[0][i].item()
            raw_label = m_model.config.id2label[idx].capitalize() 
            clinical_label = map_clinical_label(raw_label)        
            
            # LOGIC: How to display it?
            if clinical_label == "Positive":
                display_str = f"{raw_label} ({prob_percent}%)"
            else:
                display_str = f"{raw_label} ({clinical_label}) {prob_percent}%"
                
            breakdown_parts.append(display_str)
            
        final_breakdown_string = ", ".join(breakdown_parts)

        # --- PART 2: SUMMARY (HALLUCINATION FIXED) ---
        inputs = b_tokenizer([text], max_length=1024, return_tensors="pt", truncation=True)
        summary_ids = b_model.generate(
            inputs["input_ids"], 
            num_beams=4, 
            max_length=60,      # LOWERED max length
            min_length=5,       # LOWERED min length to stop AI from inventing sentences
            length_penalty=1.0, 
            early_stopping=True
        )
        summary = b_tokenizer.decode(summary_ids[0], skip_special_tokens=True)

        # --- RETURN EXACT KEYS YOUR JAVA EXPECTS ---
        return jsonify({ 
            "diagnosis": primary_diagnosis,      
            "breakdown": final_breakdown_string, 
            "summary": summary 
        })

    except Exception as e:
        print(f"ERROR: {e}")
        return jsonify({"error": str(e)}), 500

if __name__ == '__main__':
    print("\n✅ AI SERVICE READY (SUB-CATEGORY MODE)")
    app.run(port=5000, debug=False)