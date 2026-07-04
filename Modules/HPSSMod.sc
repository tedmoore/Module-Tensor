HPSSMod : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\CM_HPSSMod,{
				arg inbus, outbus, cb, gate = 1, pauseGate = 1;
				var in, chans, h, p, sig, mix, percFilterSize, harmFilterSize, maskingMode;
				in = In.ar(inbus,2);

				# mix, maskingMode, harmFilterSize, percFilterSize = In.kr(cb,4);

				chans = FluidHPSS.ar(in,harmFilterSize,percFilterSize,maskingMode,maxHarmFilterSize:99,maxPercFilterSize:99);
				h = chans.collect{arg chan; chan[0]};
				p = chans.collect{arg chan; chan[1]};
				sig = SelectX.ar(mix,[h,p]);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outbus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,4);

		synth = Synth(\CM_HPSSMod,[\inbus,inBus_,\outbus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \mix,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		MT_Toggle(
			parent: this,
			identifier: \binaryMask,
			states: [["Soft Mask"],["Binary Mask"]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \hFilt,
			controlSpec: ControlSpec(3,99,\lin,2),
			action: nil,
			initVal: 17,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \pFilt,
			controlSpec: ControlSpec(3,99,\lin,2),
			action: nil,
			initVal: 31,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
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