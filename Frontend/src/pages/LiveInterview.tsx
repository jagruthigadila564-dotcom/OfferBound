import { useEffect, useRef, useState } from 'react';
import { useLocation } from 'wouter';
import {
  ArrowLeft, Bot, Camera, CameraOff, CheckCircle2, Loader2,
  Mic, MicOff, PhoneOff, Send, Sparkles, Volume2
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { api, InterviewFeedback, InterviewQA } from '@/lib/api';

type RecognitionResult = { isFinal: boolean; 0: { transcript: string } };
type RecognitionEvent = { resultIndex: number; results: ArrayLike<RecognitionResult> };
type RecognitionInstance = {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  onresult: ((event: RecognitionEvent) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
};
type RecognitionConstructor = new () => RecognitionInstance;
type SpeechWindow = Window & {
  SpeechRecognition?: RecognitionConstructor;
  webkitSpeechRecognition?: RecognitionConstructor;
};

export default function LiveInterview() {
  const [, setLocation] = useLocation();
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const recognitionRef = useRef<RecognitionInstance | null>(null);

  const [questions, setQuestions] = useState<string[]>([]);
  const [questionIndex, setQuestionIndex] = useState(0);
  const [currentPrompt, setCurrentPrompt] = useState('');
  const [isFollowUp, setIsFollowUp] = useState(false);
  const [answer, setAnswer] = useState('');
  const [transcript, setTranscript] = useState<InterviewQA[]>([]);
  const [feedback, setFeedback] = useState<InterviewFeedback | null>(null);
  const [loading, setLoading] = useState(true);
  const [working, setWorking] = useState(false);
  const [listening, setListening] = useState(false);
  const [speaking, setSpeaking] = useState(false);
  const [cameraOn, setCameraOn] = useState(false);
  const [cameraError, setCameraError] = useState('');
  const [error, setError] = useState('');
  const [speechSupported, setSpeechSupported] = useState(true);

  useEffect(() => {
    const start = async () => {
      try {
        const resumeId = sessionStorage.getItem('lastResumeId');
        const jobDescription = sessionStorage.getItem('lastJobDescription');
        if (!resumeId || !jobDescription) throw new Error('Your resume or job description is missing. Please analyze your resume again.');
        const result = await api.startInterview(Number(resumeId), jobDescription);
        if (!result.questions?.length) throw new Error('No interview questions were generated.');
        setQuestions(result.questions);
        setCurrentPrompt(result.questions[0]);
        const speechWindow = window as SpeechWindow;
        setSpeechSupported(Boolean(speechWindow.SpeechRecognition || speechWindow.webkitSpeechRecognition));
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to prepare your interview.');
      } finally {
        setLoading(false);
      }
    };
    void start();
    return () => {
      recognitionRef.current?.stop();
      window.speechSynthesis?.cancel();
      streamRef.current?.getTracks().forEach(track => track.stop());
    };
  }, []);

  useEffect(() => {
    if (!currentPrompt || loading || feedback) return;
    window.speechSynthesis?.cancel();
    const utterance = new SpeechSynthesisUtterance(currentPrompt);
    utterance.rate = 0.95;
    utterance.onstart = () => setSpeaking(true);
    utterance.onend = () => setSpeaking(false);
    utterance.onerror = () => setSpeaking(false);
    window.speechSynthesis?.speak(utterance);
    return () => window.speechSynthesis?.cancel();
  }, [currentPrompt, loading, feedback]);

  async function enableCamera() {
    try {
      setCameraError('');
      const stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false });
      streamRef.current = stream;
      if (videoRef.current) videoRef.current.srcObject = stream;
      setCameraOn(true);
    } catch {
      setCameraError('Camera permission was not granted. You can continue the interview without video.');
      setCameraOn(false);
    }
  }

  useEffect(() => {
    if (cameraOn && videoRef.current && streamRef.current) {
      videoRef.current.srcObject = streamRef.current;
    }
  }, [cameraOn]);

  function disableCamera() {
    streamRef.current?.getTracks().forEach(track => track.stop());
    streamRef.current = null;
    if (videoRef.current) videoRef.current.srcObject = null;
    setCameraOn(false);
  }

  function startListening() {
    const speechWindow = window as SpeechWindow;
    const Recognition = speechWindow.SpeechRecognition || speechWindow.webkitSpeechRecognition;
    if (!Recognition) {
      setSpeechSupported(false);
      setError('Speech recognition is not supported in this browser. Please use a recent version of Chrome or Edge, or switch to text answer mode.');
      return;
    }
    setError('');
    const recognition = new Recognition();
    recognition.lang = 'en-IN';
    recognition.interimResults = true;
    recognition.continuous = false;
    recognition.onresult = event => {
      let finalText = '';
      for (let i = event.resultIndex; i < event.results.length; i += 1) {
        if (event.results[i].isFinal) finalText += event.results[i][0].transcript;
      }
      if (finalText.trim()) {
        setAnswer(previous => (previous.trim() ? previous.trim() + ' ' : '') + finalText.trim());
      }
    };
    recognition.onerror = event => {
      setListening(false);
      setError(event.error === 'not-allowed' ? 'Microphone permission was denied. Allow microphone access in your browser settings.' : 'Microphone recognition stopped. Please try again or type your answer.');
    };
    recognition.onend = () => setListening(false);
    recognitionRef.current = recognition;
    try {
      recognition.start();
      setListening(true);
    } catch {
      setListening(false);
      setError('Could not start the microphone. Please try again.');
    }
  }

  function stopListening() {
    recognitionRef.current?.stop();
    setListening(false);
  }

  function repeatQuestion() {
    if (!currentPrompt) return;
    window.speechSynthesis?.cancel();
    const utterance = new SpeechSynthesisUtterance(currentPrompt);
    utterance.rate = 0.95;
    utterance.onstart = () => setSpeaking(true);
    utterance.onend = () => setSpeaking(false);
    window.speechSynthesis?.speak(utterance);
  }

  async function finishInterview(finalTranscript: InterviewQA[]) {
    const resumeId = sessionStorage.getItem('lastResumeId');
    const jobDescription = sessionStorage.getItem('lastJobDescription');
    if (!resumeId || !jobDescription) throw new Error('Resume or job description is missing.');
    const result = await api.getInterviewFeedback(Number(resumeId), jobDescription, finalTranscript);
    setFeedback(result);
    disableCamera();
    window.speechSynthesis?.cancel();
  }

  async function submitAnswer() {
    if (!answer.trim() || working) {
      if (!answer.trim()) setError('Please record or enter an answer before continuing.');
      return;
    }
    stopListening();
    window.speechSynthesis?.cancel();
    const cleanAnswer = answer.trim();
    const updatedTranscript = [...transcript, { question: currentPrompt, answer: cleanAnswer }];
    setTranscript(updatedTranscript);
    setAnswer('');
    setError('');
    setWorking(true);
    try {
      if (isFollowUp) {
        const nextIndex = questionIndex + 1;
        if (nextIndex >= questions.length) {
          await finishInterview(updatedTranscript);
        } else {
          setQuestionIndex(nextIndex);
          setCurrentPrompt(questions[nextIndex]);
          setIsFollowUp(false);
        }
      } else {
        const resumeId = sessionStorage.getItem('lastResumeId');
        const jobDescription = sessionStorage.getItem('lastJobDescription');
        if (!resumeId || !jobDescription) throw new Error('Resume or job description is missing.');
        const followUp = await api.getInterviewFollowUp(
          Number(resumeId), jobDescription, currentPrompt, cleanAnswer, updatedTranscript
        );
        if (followUp.question?.trim()) {
          setCurrentPrompt(followUp.question.trim());
          setIsFollowUp(true);
        } else {
          const nextIndex = questionIndex + 1;
          if (nextIndex >= questions.length) await finishInterview(updatedTranscript);
          else {
            setQuestionIndex(nextIndex);
            setCurrentPrompt(questions[nextIndex]);
          }
        }
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to continue the interview.');
      setTranscript(updatedTranscript);
    } finally {
      setWorking(false);
    }
  }

  if (loading) {
    return <div className="min-h-screen flex items-center justify-center"><div className="text-center"><Loader2 className="h-8 w-8 animate-spin mx-auto mb-4" /><p className="text-lg font-semibold">Preparing your AI interviewer...</p><p className="text-sm text-muted-foreground mt-2">Personalizing questions from your resume and job description.</p></div></div>;
  }

  if (feedback) {
    return (
      <main className="min-h-screen bg-muted/30 px-4 py-10">
        <div className="mx-auto max-w-4xl space-y-6">
          <div><p className="text-sm font-semibold text-primary">OFFERBOUND AI</p><h1 className="text-3xl font-bold mt-2">Your interview report</h1><p className="text-muted-foreground mt-2">Feedback is based on the answers you gave during this session.</p></div>
          <div className="grid gap-4 sm:grid-cols-3">
            {[['Overall score', feedback.overall_score], ['Technical score', feedback.technical_score], ['Communication score', feedback.communication_score]].map(([label, score]) => <div key={String(label)} className="rounded-2xl border bg-background p-6 text-center"><p className="text-sm text-muted-foreground">{label}</p><p className="text-4xl font-bold mt-2">{score}<span className="text-base text-muted-foreground">/100</span></p></div>)}
          </div>
          <section className="rounded-2xl border bg-background p-6"><h2 className="font-semibold text-lg mb-2">Summary</h2><p className="text-muted-foreground leading-relaxed">{feedback.summary}</p></section>
          <div className="grid gap-4 md:grid-cols-2">
            <section className="rounded-2xl border bg-background p-6"><h2 className="font-semibold mb-3">Strengths</h2><ul className="space-y-2">{feedback.strengths.map((item, index) => <li key={index} className="flex gap-2"><CheckCircle2 className="h-4 w-4 text-green-600 mt-1 shrink-0" />{item}</li>)}</ul></section>
            <section className="rounded-2xl border bg-background p-6"><h2 className="font-semibold mb-3">Areas to improve</h2><ul className="space-y-2">{feedback.improvements.map((item, index) => <li key={index} className="flex gap-2"><span className="text-primary">•</span>{item}</li>)}</ul></section>
          </div>
          <section className="rounded-2xl border bg-background p-6"><h2 className="font-semibold mb-4">Question-by-question feedback</h2><div className="space-y-5">{feedback.question_feedback.map((item, index) => <div key={index} className="border-b last:border-0 pb-4 last:pb-0"><p className="font-medium">Q{index + 1}. {item.question}</p><p className="text-sm text-muted-foreground mt-2">{item.feedback}</p></div>)}</div></section>
          <div className="flex flex-wrap gap-3"><Button onClick={() => setLocation('/results')}>Back to results</Button><Button variant="outline" onClick={() => window.location.reload()}>Practice again</Button></div>
        </div>
      </main>
    );
  }

  if (error && !currentPrompt) {
    return <div className="min-h-screen flex items-center justify-center p-6"><div className="max-w-lg rounded-2xl border bg-background p-7"><h1 className="text-xl font-bold">Interview could not start</h1><p className="text-sm text-muted-foreground mt-3">{error}</p><Button className="mt-5" onClick={() => setLocation('/results')}>Back to results</Button></div></div>;
  }

  const progress = Math.round(((questionIndex + (isFollowUp ? 0.5 : 0)) / questions.length) * 100);

  return (
    <main className="min-h-screen bg-muted/30 px-4 py-6 md:px-8">
      <div className="mx-auto max-w-6xl">
        <header className="flex flex-wrap items-center justify-between gap-4 mb-7">
          <div><Button variant="ghost" size="sm" onClick={() => setLocation('/results')}><ArrowLeft className="h-4 w-4 mr-2" />Back to results</Button><h1 className="text-2xl md:text-3xl font-bold mt-3">Personalized AI Mock Interview</h1><p className="text-sm text-muted-foreground mt-1">A live voice-based mock interview personalized to your resume and target role.</p></div>
          <div className="rounded-full border bg-background px-4 py-2 text-sm font-medium">Question {questionIndex + 1} of {questions.length}</div>
        </header>

        <div className="h-2 rounded-full bg-muted overflow-hidden mb-6"><div className="h-full bg-primary transition-all" style={{ width: Math.min(100, progress) + '%' }} /></div>

        <div className="grid gap-6 lg:grid-cols-[1.3fr_0.7fr]">
          <section className="space-y-5">
            <div className="rounded-2xl border bg-background p-6 md:p-8">
              <div className="flex items-center gap-3 mb-5"><div className="h-11 w-11 rounded-full bg-primary/10 flex items-center justify-center"><Bot className="h-6 w-6 text-primary" /></div><div><p className="font-semibold">OfferBound AI Interviewer</p><p className="text-xs text-muted-foreground">{isFollowUp ? 'Personalized follow-up' : 'Resume and JD-based question'}</p></div><div className="ml-auto flex items-center gap-2 text-xs text-muted-foreground">{speaking && <><span className="h-2 w-2 rounded-full bg-green-500 animate-pulse" />Speaking</>}</div></div>
              <h2 className="text-xl md:text-2xl font-semibold leading-relaxed">{currentPrompt}</h2>
              <Button variant="outline" size="sm" className="mt-5" onClick={repeatQuestion}><Volume2 className="h-4 w-4 mr-2" />Repeat question</Button>
            </div>

            <div className="rounded-2xl border bg-background p-6">
              <div className="flex flex-wrap items-center justify-between gap-3 mb-3"><label className="font-semibold">Your answer</label><span className="text-xs text-muted-foreground">{listening ? 'Listening… speak clearly' : 'Speak your answer or type below'}</span></div>
              <textarea value={answer} onChange={event => setAnswer(event.target.value)} rows={6} placeholder="Your spoken answer will appear here. You can also type if you prefer..." className="w-full rounded-xl border bg-background p-4 text-sm outline-none focus:ring-2 focus:ring-primary resize-y" />
              {!speechSupported && <p className="text-xs text-amber-700 mt-2">Speech recognition is unavailable in this browser. Text answers are still supported.</p>}
              <div className="flex flex-wrap gap-3 mt-4">
                <Button type="button" variant={listening ? 'destructive' : 'outline'} onClick={listening ? stopListening : startListening} disabled={working}>{listening ? <><MicOff className="h-4 w-4 mr-2" />Stop listening</> : <><Mic className="h-4 w-4 mr-2" />Answer with microphone</>}</Button>
                <Button type="button" onClick={submitAnswer} disabled={working || !answer.trim()}>{working ? <><Loader2 className="h-4 w-4 mr-2 animate-spin" />Thinking…</> : <><Send className="h-4 w-4 mr-2" />Submit answer</>}</Button>
              </div>
              {error && <p role="alert" className="text-sm text-destructive mt-3">{error}</p>}
            </div>
          </section>

          <aside className="space-y-5">
            <section className="rounded-2xl border bg-background p-4">
              <div className="flex items-center justify-between mb-3"><div><p className="font-semibold">Camera preview</p><p className="text-xs text-muted-foreground">Visible only in this browser tab</p></div><span className={'text-xs rounded-full px-2 py-1 ' + (cameraOn ? 'bg-green-100 text-green-800' : 'bg-muted text-muted-foreground')}>{cameraOn ? 'Camera on' : 'Camera off'}</span></div>
              <div className="aspect-video rounded-xl bg-slate-950 overflow-hidden flex items-center justify-center">
                {cameraOn ? <video ref={videoRef} autoPlay muted playsInline className="w-full h-full object-cover" /> : <div className="text-center text-slate-300"><Camera className="h-9 w-9 mx-auto mb-2 opacity-70" /><p className="text-xs">Your camera preview will appear here</p></div>}
              </div>
              <Button className="w-full mt-3" variant="outline" onClick={cameraOn ? disableCamera : enableCamera}>{cameraOn ? <><CameraOff className="h-4 w-4 mr-2" />Turn camera off</> : <><Camera className="h-4 w-4 mr-2" />Turn camera on</>}</Button>
              {cameraError && <p className="text-xs text-destructive mt-2">{cameraError}</p>}
            </section>

            <section className="rounded-2xl border bg-background p-5 space-y-3">
              <div className="flex items-center gap-2"><Sparkles className="h-5 w-5 text-primary" /><h2 className="font-semibold">Interview tips</h2></div>
              <ul className="text-sm text-muted-foreground space-y-2 list-disc pl-5"><li>Speak at a natural pace and structure your answer.</li><li>Use specific examples from your projects and experience.</li><li>It is okay to pause briefly before answering.</li></ul>
            </section>

            <section className="rounded-2xl border border-green-200 bg-green-50/70 p-4 dark:bg-green-950/20 dark:border-green-900">
              <p className="text-sm font-semibold text-green-900 dark:text-green-200">Privacy-first session</p>
              <p className="text-xs leading-relaxed text-green-900/80 dark:text-green-200/80 mt-2">OfferBound does not record or upload webcam video. The camera preview stays in your browser. Browser speech recognition may process microphone audio through your browser's speech service; only the resulting transcript is sent to OfferBound's AI service to generate feedback. No audio recording is saved by OfferBound.</p>
            </section>
          </aside>
        </div>

        <footer className="flex justify-end mt-6"><Button variant="ghost" onClick={() => { stopListening(); disableCamera(); window.speechSynthesis?.cancel(); setLocation('/results'); }}><PhoneOff className="h-4 w-4 mr-2" />Leave interview</Button></footer>
      </div>
    </main>
  );
}
