InputSelect : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_InputSelect,{
				arg input_bus_0, input_bus_1, cb, outbus;
				var sig0 = In.ar(input_bus_0,ModuleTensor.numChannelsPerBus);
				var sig1 = In.ar(input_bus_1,ModuleTensor.numChannelsPerBus);
				var mix = In.kr(cb);
				var sig = SelectX.ar(mix,[sig0,sig1]);
				Out.ar(outbus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		synth = Synth(\MT_InputSelect,[\outbus,outBus_,\cb,cb],target);

		// <gui-stuff>

		2.do{
			arg i;

			this.addGui(
				StaticText().string_("Input %".format(i));
			);

			MT_DragSink(
				parent: this,
				identifier: "input%".format(i).asSymbol,
				action: {
					arg ds;
					var bus_ev = MT_InputBusAssign.id2bus[ds.object];
					var param = "input_bus_%".format(i).asSymbol;
					synth.set(param,bus_ev.bus);
					ds.string_(bus_ev.nameString);
				}
			);
		};

		this.addSlider(
			label: \mix,
			controlSpec: nil.asSpec,
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb,synth),
		);

		// </gui-stuff>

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