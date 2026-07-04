PitchDelayDJ : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\CM_PitchDelayDJ,{
				arg cb, inBus, outBus, gate = 1, pauseGate = 1;
				var disp = 0.5;
				var delbuf = 10;
				var in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				var sig, shift, fb, maxdel, open;

				# shift, fb, maxdel, open = In.kr(cb,4);

				in = in * open.lag(0.03);

				sig = PitchShift.ar(Mix(in).dup + LocalIn.ar(2),disp,shift.lag(0.1).midiratio,timeDispersion:LFDNoise3.kr(1).range(0.1,disp));
				sig = DelayC.ar(sig,delbuf,LFDNoise3.kr(0.05.dup).exprange(0.01,maxdel.lag(0.1)));
				sig = LeakDC.ar(sig);
				sig = sig * PauseFreeGate(gate,pauseGate);
				sig = Compander.ar(sig,sig,-10.dbamp,1,4.reciprocal);
				LocalOut.ar(sig.reverse * fb.lag(0.1).dbamp);
				// sig = Limiter.ar(sig,-3.dbamp);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,4);

		synth = Synth(\CM_PitchDelayDJ,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		MT_Toggle(
			parent: this,
			identifier: \open,
			states: [["closed",Color.black,Color.gray],["open",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \shift,
			controlSpec: ControlSpec(-24,24),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \maxDel,
			controlSpec: ControlSpec(0.01,10,\exp),
			action: nil,
			initVal: 10,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \fb,
			controlSpec: ControlSpec(-30,-0.1),
			action: nil,
			initVal: -0.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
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