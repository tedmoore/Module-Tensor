BigTone : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\CM_BigTone,{
				arg outBus, cb, pauseGate = 1, gate = 1;
				var sig,
				freq,
				foldoscAmp,
				lockhartGain,
				lockhartBias,
				lpffreq,
				res,
				ovdr,
				maxDel,
				hpffreq,
				mimuGain;

				# freq, foldoscAmp, lockhartGain, lockhartBias, lpffreq, res, ovdr, maxDel, hpffreq, mimuGain = In.kr(cb,10);

				sig = AnalogFoldOsc.ar((freq * LFDNoise3.kr(1,0.1).midiratio),foldoscAmp.lag(0.01));
				sig = LockhartWavefolder.ar((sig * lockhartGain.dbamp) + lockhartBias.lag(0.01),2);
				sig = VAKorg35.ar(sig,lpffreq.lag(0.01),res.lag(0.01),ovdr.lag(0.01));
				sig = HPF.ar(sig,hpffreq);
				sig = AllpassC.ar(sig,1,LFDNoise3.kr(0.1.dup(ModuleTensor.numChannelsPerBus)).range(0,maxDel.lag(0.03)),0.5);
				//sig = RHPF.ar(sig,hpffreq.lag(0.01),0.4);
				sig = MiMu.ar(sig,mimuGain.dbamp);
				sig = Limiter.ar(sig);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,10);

		synth = Synth(\CM_BigTone,[\cb,cb,\outBus,outBus_],target);

		this.addSlider(
			label: \freq,
			controlSpec: ControlSpec(20,20000,\exp),
			action: nil,
			initVal: 40,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \foldOscAmp,
			controlSpec: ControlSpec(1,5),
			action: nil,
			initVal: 2,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \foldGain,
			controlSpec: ControlSpec(0,20),
			action: nil,
			initVal: 5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \foldBias,
			controlSpec: ControlSpec(0.01,0.99),
			action: nil,
			initVal: 0.5,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \lpfFreq,
			controlSpec: ControlSpec(20,20000,\exp),
			action: nil,
			initVal: 200,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \resonance,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.7,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
		);

		this.addSlider(
			label: \overdrive,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.4,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(6),synth)
		);

		this.addSlider(
			label: \hpfFreq,
			controlSpec: ControlSpec(10,20000,\exp),
			action: nil,
			initVal: 10,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(8),synth)
		);

		this.addSlider(
			label: \maxDel,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.2,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(7),synth)
		);

		this.addSlider(
			label: \mimuGain,
			controlSpec: ControlSpec(0,40),
			action: nil,
			initVal: 10,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(9),synth)
		);

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}