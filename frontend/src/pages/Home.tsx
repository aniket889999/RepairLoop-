import { ArrowRight, Cpu, GitCompare, MapPin, Recycle, Search, Timer } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useClientConfig } from '../lib/config';

const FEATURES = [
  { icon: Cpu, title: 'Smart diagnosis', text: 'Pick symptoms and describe the problem. Weighted rules rank the likely problems with confidence scores, reasons and next steps.' },
  { icon: Search, title: 'Compatible parts', text: 'Verified compatibility records plus spec-level fitment matching across brands.' },
  { icon: MapPin, title: 'Ranked technicians', text: 'Ranked on rating, expertise, estimated charges, availability and experience, with the reasons for each one.' },
  { icon: GitCompare, title: 'Cost estimator', text: 'Parts + labour + additional charges before you confirm, then compared with the technician\'s final quotation.' },
  { icon: Timer, title: 'Live tracking', text: 'Six-stage lifecycle with a complete audit trail and automatic notifications.' },
  { icon: Recycle, title: 'Repair vs replace', text: 'See the saving, device value and e-waste avoided before you decide.' },
];

export function Home() {
  const config = useClientConfig();
  return (
    <>
      <section className="hero">
        <div>
          <h1>Fix it, don’t bin it.</h1>
          <p className="lead">RepairLoop connects you with trusted repair technicians and compatible spare parts, so repairing your
            laptop, phone or appliance is simple, affordable and transparent.</p>
          <div className="row gap">
            <Link to="/register" className="btn btn-primary">Start a repair <ArrowRight size={16} /></Link>
            <Link to="/parts" className="btn btn-secondary">Find a spare part</Link>
            <Link to="/impact" className="btn btn-link"><Recycle size={16} /> See our e-waste impact</Link>
          </div>
          {config?.demoMode && <p className="muted small">Demo logins: customer@repairloop.dev / Customer@123 · ravi@repairloop.dev / Tech@1234 · admin@repairloop.dev / Admin@123</p>}
        </div>
        <div className="hero-card">
          <div className="hero-stat"><strong>₹3,000</strong><span>Estimated repair</span></div>
          <div className="hero-stat"><strong>₹15,000</strong><span>New replacement</span></div>
          <div className="hero-stat accent"><strong>₹12,000</strong><span>Saved by repairing</span></div>
        </div>
      </section>
      <section className="features">
        {FEATURES.map(({ icon: Icon, title, text }) => (
          <div key={title} className="feature"><Icon size={22} /><h3>{title}</h3><p>{text}</p></div>
        ))}
      </section>
    </>
  );
}
