FdbkControl : MT_Module {
	const <fftSize = 2048;
	var privateBus,
	filterGroup,
	inSynth,
	cb,
	outSynth,
	waitMin,
	waitMax,
	updateWaitTime,
	oscfunc,
	controlling;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_feedbackFilterer_in,{
				arg privateBus,inBus, cb, replyID;
				var hpfreq, lpfreq, sig, freq, db, thresh;
				# hpfreq, lpfreq, thresh = In.kr(cb,3);
				sig = Mix(In.ar(inBus,ModuleTensor.numChannelsPerBus));
				sig = HPF.ar(HPF.ar(HPF.ar(sig,hpfreq),hpfreq),hpfreq);
				sig = LPF.ar(LPF.ar(LPF.ar(sig,lpfreq),lpfreq),lpfreq);
				sig = Limiter.ar(sig);

				# freq, db = FluidSineFeature.kr(sig,1,magUnit:1);

				SendReply.kr(Impulse.kr(10) * (db > thresh),"/feedback-filter-peak",freq,replyID);

				Out.ar(privateBus,sig);
			}).add;

			SynthDef(\cm_feedbackFilterer_notch,{
				arg freq,outBus,waitTime, dbDown, fadeTime, gate = 1;
				var in, dB;
				in = In.ar(outBus);
				dB = EnvGen.kr(Env([0,dbDown,dbDown,0],[fadeTime,waitTime-fadeTime,2]),doneAction:2);
				in = BPeakEQ.ar(in,freq,0.05,dB);
				in = in * EnvGen.kr(Env([1,0],[1],releaseNode:0),gate,doneAction:2);
				ReplaceOut.ar(outBus,in);
			}).add;

			SynthDef(\cm_feedbackFilterer_out,{
				arg outBus,privateBus,gate = 1,pauseGate = 1;
				var sig;
				sig = In.ar(privateBus,1);
				sig = sig.dup(4);
				sig = Limiter.ar(sig);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	synth {
		^nil;
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var replyID = UniqueID.next;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,3);
		filterGroup = Group(target);
		privateBus = Bus.audio(target.server);

		inSynth = Synth(\cm_feedbackFilterer_in,[
			\privateBus,privateBus,
			\inBus,inBus_,
			\cb,cb,
			\replyID,replyID
		],filterGroup,\addBefore);

		outSynth = Synth(\cm_feedbackFilterer_out,[
			\outBus,outBus_,
			\privateBus,privateBus
		],filterGroup,\addAfter);

		MT_Toggle(
			parent: this,
			identifier: \controlling,
			states: [
				["Not Controlling",Color.black,Color.yellow],
				["Controlling",Color.black,Color.green]
			],
			action: {arg t; controlling = t.value.asBoolean},
			initState: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget()
		);

		this.addSlider(
			label: \hpfreq,
			controlSpec: \freq.asSpec,
			action: nil,
			initVal: 240,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),inSynth)
		);

		this.addSlider(
			label: \lpfreq,
			controlSpec: \freq.asSpec,
			action: nil,
			initVal: 1200,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),inSynth)
		);

		this.addSlider(
			label: \thresh,
			controlSpec: ModuleTensor.volumeControlSpec,
			initVal: -40,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),inSynth)
		);

		this.addSlider(
			label: \dbDown,
			controlSpec: ControlSpec(-13.0,0.0,-3.0,0.1),
			action: {
				arg sl;
				filterGroup.set(\dbDown,sl.value);
			},
			initVal: -2,
			initAction: true,
			synthParamTarget: SynthParamTarget()
		);

		this.addSlider(
			label: \fadeTime,
			controlSpec: ControlSpec(1,12),
			action: {
				arg sl;
				filterGroup.set(\fadeTime,sl.value);
			},
			initVal: 4,
			initAction: true,
			synthParamTarget: SynthParamTarget()
		);

		this.addSlider(
			label: \waitMin,
			controlSpec: ControlSpec(1,50),
			action: {
				arg sl;
				waitMin = sl.value;
			},
			initVal: 12,
			initAction: true,
			synthParamTarget: SynthParamTarget()
		);

		this.addSlider(
			label: \waitMax,
			controlSpec: ControlSpec(1,50),
			action: {
				arg sl;
				waitMax = sl.value;
			},
			initVal: 15,
			initAction: true,
			synthParamTarget: SynthParamTarget()
		);

		this.finishGUI;

		oscfunc = OSCFunc({
			arg msg;
			var repID = msg[2];
			defer{
				if((repID == replyID) && controlling){
					var freq = msg[3];
					Synth(\cm_feedbackFilterer_notch,[
						\freq,freq,
						\outBus,privateBus,
						\waitTime,rrand(waitMin,waitMax),
						\dbDown,saveItems[\dbDown].value,
						\fadeTime,saveItems[\fadeTime].value
					],filterGroup);
				}
			}
		},"/feedback-filter-peak");
	}

	free {
		this.removeAssignmentsFromHIDManager;
		outSynth.set(\gate,0);
		cb.free;
		inSynth.free;
		filterGroup.set(\gate,0);
		win.close;
		oscfunc.free;
	}

	run {
		arg bool;
		inSynth.run(bool);
		filterGroup.run(bool);
		if(bool){ outSynth.run(true) };
		outSynth.set(\pauseGate,bool.asInteger);
	}
}
