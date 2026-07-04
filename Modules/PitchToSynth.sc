PitchToSynth : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\CM_PitchToSynth,{
				arg cb, inbus, outbus, gate = 1, pauseGate = 1, t_tone;
				var n = 6;
				var in = In.ar(inbus,2);
				var pitch, conf, trig, sig, pitch_s,loudness_s,conf_s, conf_b, loudness_b, trigs;
				var loudness = FluidLoudness.kr(in,[\loudness]);
				var loudness_thresh, conf_thresh, durthresh;

				# loudness_thresh, conf_thresh, durthresh = In.kr(cb,3);

				# pitch, conf = FluidPitch.kr(Mix(in),algorithm:2,minFreq:80,maxFreq:3000,unit:1,windowSize:4096);

				conf_b = conf > conf_thresh;
				loudness_b = loudness > loudness_thresh;

				conf_s = Sweep.kr(conf_b) * conf_b;
				loudness_s = Sweep.kr(loudness_b) * loudness_b;
				pitch_s = Sweep.kr(1-Changed.kr(pitch,1));

				trig = (conf_s > durthresh) * (loudness_s > durthresh) * (pitch_s > durthresh);

				trig = trig + (Dust.kr(30.reciprocal) * conf_b * loudness_b) + t_tone;

				trig = Trig.kr(trig,6);

				trigs = (Stepper.kr(trig,0,0,n-1,1) + (0..(n-1))) % n;

				sig = n.collect{
					arg i;
					var pit, si, fenv, penv, env, tr, att, rel;

					tr = trigs[i] < 0.5;

					pit = Latch.kr(pitch,tr).midicps;

					att = TRand.kr(12,30,tr);
					rel = TRand.kr(12,30,tr);

					si = LFPulse.ar(pit * TWChoose.kr(tr,[0.25,0.5,2/3,1],[2,3,1,1],1) * LFDNoise1.kr(0.2.dup).range(-0.25,0.25).midiratio,width:LFDNoise1.kr(0.2.dup).range(0.1,0.9));
					env = EnvGen.kr(Env([0,1,0],[att,rel],-3),tr);
					fenv = EnvGen.kr(Env([pit,10000,pit],[att,rel],\exp),tr);
					penv = EnvGen.kr(Env([TRand.kr(-1,1,tr),TRand.kr(-1,1,tr)],att+rel),tr);
					si = SelectX.ar(TWChoose.kr(tr,[0,1],[5,1],1),[si,RLPF.ar(si,fenv,0.1)]);
					si = si * env;
				};

				sig = Mix(sig) * -12.dbamp;
				sig = LeakDC.ar(sig);
				sig = Compander.ar(sig,sig,-10.dbamp,1,4.reciprocal);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outbus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,3);

		synth = Synth(\CM_PitchToSynth,[\inbus,inBus_,\outbus,outBus_,\cb,cb],target);

		MT_Slider(
			parent: this,
			label: \LoudThresh,
			controlSpec: ControlSpec(-130,0,-3),
			action: nil,
			initVal: -40,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		MT_Slider(
			parent: this,
			label: \ConfThresh,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.6,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		MT_Slider(
			parent: this,
			label: \DurThresh,
			controlSpec: ControlSpec(0.2,10,\exp),
			action: nil,
			initVal: 4,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		MT_Button(
			parent: this,
			identifier: \triggerTone,
			state: ["Trigger Tone"],
			action: {
				synth.set(\t_tone,1);
			}
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}